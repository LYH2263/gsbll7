package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.entity.WeeklyReport;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.WeeklyReportRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Review analytics & operations decision support.
 *
 * Metric rule (obeyed strictly):
 *  - Average score / good-rate / tag ratios / rankings are computed over APPROVED reviews ONLY.
 *  - Total review "volume" counts ALL reviews regardless of status (submissions).
 *  - Backlog = count of pending. Good review = rating>=4. Low/negative review = rating<=2.
 */
@Service
public class AnalyticsService {

    private static final String[] CANONICAL_TAGS = {"风景", "交通", "餐饮", "服务"};

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewReportRepository reviewReportRepository;

    @Autowired
    private WeeklyReportRepository weeklyReportRepository;

    /**
     * Trailing N-day overview (7 or 30). Volume counts ALL reviews; averages/tags use APPROVED only.
     */
    public Map<String, Object> overview(int days) {
        if (days <= 0) {
            days = 7;
        }
        LocalDate today = LocalDate.now();
        LocalDate rangeStart = today.minusDays(days - 1L);

        List<Review> all = reviewRepository.findAll();

        List<String> dates = new ArrayList<>();
        List<Long> volumeTrend = new ArrayList<>();
        List<Double> avgTrend = new ArrayList<>();

        for (int i = 0; i < days; i++) {
            LocalDate day = rangeStart.plusDays(i);
            dates.add(day.toString());
            long volume = 0;
            double approvedSum = 0;
            int approvedCount = 0;
            for (Review r : all) {
                if (r.getCreatedAt() == null || !r.getCreatedAt().toLocalDate().equals(day)) {
                    continue;
                }
                volume++;
                if ("approved".equals(r.getStatus()) && r.getRating() != null) {
                    approvedSum += r.getRating();
                    approvedCount++;
                }
            }
            volumeTrend.add(volume);
            avgTrend.add(approvedCount == 0 ? 0.0 : round1(approvedSum / approvedCount));
        }

        // Current backlogs
        long pendingBacklog = 0;
        long sensitivePending = 0;
        for (Review r : all) {
            if ("pending".equals(r.getStatus())) {
                pendingBacklog++;
                sensitivePending++;
            }
        }
        long reportPending = 0;
        for (ReviewReport rep : reviewReportRepository.findAll()) {
            if ("pending".equals(rep.getStatus())) {
                reportPending++;
            }
        }

        // Tag ratio over APPROVED reviews in range
        Map<String, Long> tagCounts = new LinkedHashMap<>();
        for (String t : CANONICAL_TAGS) {
            tagCounts.put(t, 0L);
        }
        long totalVolume = 0;
        double rangeApprovedSum = 0;
        int rangeApprovedCount = 0;
        for (Review r : all) {
            if (r.getCreatedAt() == null) {
                continue;
            }
            LocalDate created = r.getCreatedAt().toLocalDate();
            if (created.isBefore(rangeStart) || created.isAfter(today)) {
                continue;
            }
            totalVolume++;
            if ("approved".equals(r.getStatus())) {
                if (r.getRating() != null) {
                    rangeApprovedSum += r.getRating();
                    rangeApprovedCount++;
                }
                if (r.getTags() != null && !r.getTags().isEmpty()) {
                    for (String t : CANONICAL_TAGS) {
                        if (r.getTags().contains(t)) {
                            tagCounts.put(t, tagCounts.get(t) + 1);
                        }
                    }
                }
            }
        }

        List<Map<String, Object>> tagRatio = new ArrayList<>();
        for (String t : CANONICAL_TAGS) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", t);
            m.put("value", tagCounts.get(t));
            tagRatio.add(m);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("dates", dates);
        result.put("volumeTrend", volumeTrend);
        result.put("avgTrend", avgTrend);
        result.put("pendingBacklog", pendingBacklog);
        result.put("reportPending", reportPending);
        result.put("sensitivePending", sensitivePending);
        result.put("tagRatio", tagRatio);
        result.put("totalVolume", totalVolume);
        result.put("approvedAvg", rangeApprovedCount == 0 ? 0.0 : round1(rangeApprovedSum / rangeApprovedCount));
        return result;
    }

    /**
     * Ranking grouped by attraction over APPROVED reviews within [start,end] (null = all time).
     * Sorted desc by avg. Caller decides top/bottom.
     */
    public List<Map<String, Object>> ranking(LocalDate start, LocalDate end) {
        List<Review> all = reviewRepository.findAll();
        Map<Long, List<Review>> byAttraction = new LinkedHashMap<>();
        for (Review r : all) {
            if (!"approved".equals(r.getStatus())) {
                continue;
            }
            if (start != null || end != null) {
                if (r.getCreatedAt() == null) {
                    continue;
                }
                LocalDate created = r.getCreatedAt().toLocalDate();
                if (start != null && created.isBefore(start)) {
                    continue;
                }
                if (end != null && created.isAfter(end)) {
                    continue;
                }
            }
            if (r.getAttractionId() == null) {
                continue;
            }
            byAttraction.computeIfAbsent(r.getAttractionId(), k -> new ArrayList<>()).add(r);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, List<Review>> e : byAttraction.entrySet()) {
            List<Review> list = e.getValue();
            double sum = 0;
            int good = 0;
            int count = 0;
            String name = null;
            for (Review r : list) {
                if (r.getRating() != null) {
                    sum += r.getRating();
                    count++;
                    if (r.getRating() >= 4) {
                        good++;
                    }
                }
                if (name == null && r.getAttractionName() != null) {
                    name = r.getAttractionName();
                }
            }
            Map<String, Object> m = new HashMap<>();
            m.put("attractionId", e.getKey());
            m.put("attractionName", name);
            m.put("avg", count == 0 ? 0.0 : round1(sum / count));
            m.put("count", count);
            m.put("goodRate", count == 0 ? 0.0 : round1(good * 100.0 / count));
            result.add(m);
        }
        result.sort((a, b) -> Double.compare((Double) b.get("avg"), (Double) a.get("avg")));
        return result;
    }

    /**
     * Low reviews (rating<=2). If handleStatus is provided, filter by it; treating null handleStatus
     * as the "pending" bucket. Ordered by createdAt desc.
     */
    public List<Review> negativeList(String handleStatus) {
        List<Review> all = reviewRepository.findAll();
        List<Review> result = new ArrayList<>();
        boolean filter = handleStatus != null && !handleStatus.isEmpty();
        for (Review r : all) {
            if (r.getRating() == null || r.getRating() > 2) {
                continue;
            }
            if (filter) {
                String hs = r.getHandleStatus();
                if ("pending".equals(handleStatus)) {
                    if (hs != null && !hs.isEmpty() && !"pending".equals(hs)) {
                        continue;
                    }
                } else if (!handleStatus.equals(hs)) {
                    continue;
                }
            }
            result.add(r);
        }
        result.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
            if (a.getCreatedAt() == null) return 1;
            if (b.getCreatedAt() == null) return -1;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });
        return result;
    }

    /**
     * Assign/handle a negative review. status must be one of {pending,processing,closed}.
     */
    public Review handleNegative(Long id, String handler, String note, String status) {
        if (status == null || !("pending".equals(status) || "processing".equals(status) || "closed".equals(status))) {
            throw new IllegalArgumentException("处理状态必须是 pending/processing/closed");
        }
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        review.setHandler(handler);
        review.setHandleNote(note);
        review.setHandleStatus(status);
        review.setHandleTime(LocalDateTime.now());
        return reviewRepository.save(review);
    }

    /**
     * Compute natural-week (Mon-Sun) buckets covering all existing reviews, persist and return
     * them ordered by weekStart desc. Existing rows are cleared first (deleteAll then saveAll).
     */
    public List<WeeklyReport> generateWeeklyReports() {
        List<Review> all = reviewRepository.findAll();
        List<ReviewReport> reports = reviewReportRepository.findAll();

        // Determine week buckets keyed by Monday date
        TreeMap<LocalDate, List<Review>> weeks = new TreeMap<>();
        for (Review r : all) {
            if (r.getCreatedAt() == null) {
                continue;
            }
            LocalDate monday = mondayOf(r.getCreatedAt().toLocalDate());
            weeks.computeIfAbsent(monday, k -> new ArrayList<>()).add(r);
        }

        weeklyReportRepository.deleteAll();

        List<WeeklyReport> saved = new ArrayList<>();
        Double prevAvg = null;
        for (Map.Entry<LocalDate, List<Review>> e : weeks.entrySet()) {
            LocalDate weekStart = e.getKey();
            LocalDate weekEnd = weekStart.plusDays(6);
            List<Review> list = e.getValue();

            int reviewCount = list.size();
            double approvedSum = 0;
            int approvedCount = 0;
            int sensitiveHits = 0;
            int negativeTotal = 0;
            int negativeClosed = 0;
            for (Review r : list) {
                if ("approved".equals(r.getStatus()) && r.getRating() != null) {
                    approvedSum += r.getRating();
                    approvedCount++;
                }
                if ("pending".equals(r.getStatus())) {
                    sensitiveHits++;
                }
                if (r.getRating() != null && r.getRating() <= 2) {
                    negativeTotal++;
                    if ("closed".equals(r.getHandleStatus())) {
                        negativeClosed++;
                    }
                }
            }
            double avgRating = approvedCount == 0 ? 0.0 : round1(approvedSum / approvedCount);

            int newReports = 0;
            for (ReviewReport rep : reports) {
                if (rep.getCreatedAt() == null) {
                    continue;
                }
                LocalDate d = rep.getCreatedAt().toLocalDate();
                if (!d.isBefore(weekStart) && !d.isAfter(weekEnd)) {
                    newReports++;
                }
            }

            double closeRate = negativeTotal == 0 ? 0.0 : round1(negativeClosed * 100.0 / negativeTotal);
            Double avgDelta = prevAvg == null ? 0.0 : round1(avgRating - prevAvg);

            WeeklyReport wr = new WeeklyReport();
            wr.setWeekLabel(weekLabel(weekStart));
            wr.setWeekStart(weekStart);
            wr.setWeekEnd(weekEnd);
            wr.setReviewCount(reviewCount);
            wr.setAvgRating(avgRating);
            wr.setAvgDelta(avgDelta);
            wr.setNewReports(newReports);
            wr.setSensitiveHits(sensitiveHits);
            wr.setNegativeTotal(negativeTotal);
            wr.setNegativeClosed(negativeClosed);
            wr.setCloseRate(closeRate);
            wr.setSummary(buildSummary(wr));
            saved.add(weeklyReportRepository.save(wr));

            prevAvg = avgRating;
        }

        return weeklyReportRepository.findAllByOrderByWeekStartDesc();
    }

    private String buildSummary(WeeklyReport wr) {
        StringBuilder sb = new StringBuilder();
        sb.append(wr.getWeekLabel()).append("（").append(wr.getWeekStart()).append(" ~ ").append(wr.getWeekEnd()).append("）");
        sb.append("共收到评价 ").append(wr.getReviewCount()).append(" 条，");
        sb.append("已通过评价平均分 ").append(wr.getAvgRating());
        if (wr.getAvgDelta() != null && wr.getAvgDelta() != 0.0) {
            sb.append("（较上周").append(wr.getAvgDelta() > 0 ? "上升" : "下降").append(Math.abs(wr.getAvgDelta())).append("）");
        }
        sb.append("。");
        sb.append("新增举报 ").append(wr.getNewReports()).append(" 条，");
        sb.append("进入待审(敏感命中) ").append(wr.getSensitiveHits()).append(" 条。");
        sb.append("负面评价 ").append(wr.getNegativeTotal()).append(" 条，已闭环 ").append(wr.getNegativeClosed())
                .append(" 条，闭环率 ").append(wr.getCloseRate()).append("%。");
        return sb.toString();
    }

    private LocalDate mondayOf(LocalDate date) {
        return date.with(DayOfWeek.MONDAY);
    }

    private String weekLabel(LocalDate weekStart) {
        int year = weekStart.get(IsoFields.WEEK_BASED_YEAR);
        int week = weekStart.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        return String.format("%d-W%02d", year, week);
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
