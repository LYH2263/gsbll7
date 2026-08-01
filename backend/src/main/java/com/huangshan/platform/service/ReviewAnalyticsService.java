package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.WeeklyReport;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.WeeklyReportRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewAnalyticsService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private WeeklyReportRepository weeklyReportRepository;

    public Map<String, Object> getDashboard(int days) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(days - 1).with(LocalTime.MIN);

        List<Review> all = reviewRepository.findAll();
        List<Review> inRange = all.stream()
                .filter(r -> r.getCreatedAt() != null
                        && !r.getCreatedAt().isBefore(start)
                        && !r.getCreatedAt().isAfter(end))
                .collect(Collectors.toList());

        List<String> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        List<Double> avgs = new ArrayList<>();

        Calendar cal = Calendar.getInstance();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = end.minusDays(i).toLocalDate();
            dates.add(day.toString().substring(5));
            LocalDateTime dayStart = day.atStartOfDay();
            LocalDateTime dayEnd = day.atTime(LocalTime.MAX);
            List<Review> dayReviews = inRange.stream()
                    .filter(r -> !r.getCreatedAt().isBefore(dayStart) && !r.getCreatedAt().isAfter(dayEnd))
                    .collect(Collectors.toList());
            counts.add((long) dayReviews.size());
            double avg = dayReviews.isEmpty() ? 0.0
                    : Math.round(dayReviews.stream().mapToInt(Review::getRating).average().orElse(0) * 10.0) / 10.0;
            avgs.add(avg);
        }

        long pendingCount = all.stream().filter(r -> "PENDING".equals(r.getStatus())).count();
        long hiddenCount = all.stream().filter(r -> "HIDDEN".equals(r.getStatus())).count();
        long sensitiveHits = all.stream().filter(r -> Boolean.TRUE.equals(r.getSensitiveHit())).count();
        long negativePending = all.stream()
                .filter(r -> r.getRating() != null && r.getRating() <= 2
                        && !"CLOSED".equals(r.getHandleStatus()))
                .count();

        Map<String, Long> tagCount = new LinkedHashMap<>();
        String[] tags = {"风景", "交通", "餐饮", "服务", "性价比", "体验"};
        for (String t : tags) tagCount.put(t, 0L);
        for (Review r : all) {
            if (r.getTags() == null) continue;
            for (String t : tags) {
                if (r.getTags().contains(t)) tagCount.merge(t, 1L, Long::sum);
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("dates", dates);
        data.put("counts", counts);
        data.put("averages", avgs);
        data.put("totalInRange", inRange.size());
        data.put("pendingCount", pendingCount);
        data.put("hiddenCount", hiddenCount);
        data.put("sensitiveHits", sensitiveHits);
        data.put("negativePending", negativePending);
        data.put("tagDistribution", tagCount);
        return data;
    }

    public List<Map<String, Object>> getRanking(String sortBy, LocalDateTime startTime, LocalDateTime endTime) {
        List<Review> all = reviewRepository.findAll().stream()
                .filter(r -> "APPROVED".equals(r.getStatus()))
                .filter(r -> startTime == null || (r.getCreatedAt() != null && !r.getCreatedAt().isBefore(startTime)))
                .filter(r -> endTime == null || (r.getCreatedAt() != null && !r.getCreatedAt().isAfter(endTime)))
                .collect(Collectors.toList());

        Map<Long, List<Review>> byAttraction = all.stream()
                .collect(Collectors.groupingBy(Review::getAttractionId));

        List<Map<String, Object>> ranking = new ArrayList<>();
        byAttraction.forEach((attractionId, reviews) -> {
            double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0);
            long positive = reviews.stream().filter(r -> r.getRating() >= 4).count();
            Map<String, Object> item = new HashMap<>();
            item.put("attractionId", attractionId);
            item.put("attractionName", reviews.get(0).getAttractionName());
            item.put("averageRating", Math.round(avg * 10.0) / 10.0);
            item.put("reviewCount", reviews.size());
            item.put("positiveRate", reviews.isEmpty() ? 0 : Math.round((double) positive / reviews.size() * 1000) / 10.0);
            ranking.add(item);
        });

        Comparator<Map<String, Object>> cmp;
        switch (sortBy == null ? "average" : sortBy) {
            case "count":
                cmp = Comparator.comparingInt(m -> ((Number) m.get("reviewCount")).intValue()).reversed();
                break;
            case "positiveRate":
                cmp = Comparator.comparingDouble(m -> ((Number) m.get("positiveRate")).doubleValue()).reversed();
                break;
            default:
                cmp = Comparator.comparingDouble(m -> ((Number) m.get("averageRating")).doubleValue()).reversed();
        }
        ranking.sort(cmp);
        return ranking;
    }

    public List<Review> getNegativeReviews(String handleStatus) {
        return reviewRepository.findAll().stream()
                .filter(r -> r.getRating() != null && r.getRating() <= 2)
                .filter(r -> handleStatus == null || handleStatus.isEmpty()
                        || handleStatus.equals(r.getHandleStatus())
                        || (handleStatus.equals("PENDING") && r.getHandleStatus() == null))
                .sorted(Comparator.comparing(Review::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    public List<WeeklyReport> getWeeklyReports() {
        return weeklyReportRepository.findAllByOrderByWeekStartDesc();
    }

    public WeeklyReport generateWeeklyReport(LocalDate weekStart) {
        LocalDate weekEnd = weekStart.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        LocalDateTime start = weekStart.atStartOfDay();
        LocalDateTime end = weekEnd.atTime(LocalTime.MAX);

        List<Review> all = reviewRepository.findAll();
        List<Review> inWeek = all.stream()
                .filter(r -> r.getCreatedAt() != null
                        && !r.getCreatedAt().isBefore(start)
                        && !r.getCreatedAt().isAfter(end))
                .collect(Collectors.toList());

        LocalDate prevStart = weekStart.minusWeeks(1);
        LocalDateTime prevStartDt = prevStart.atStartOfDay();
        LocalDateTime prevEndDt = weekStart.minusDays(1).atTime(LocalTime.MAX);
        List<Review> prevWeek = all.stream()
                .filter(r -> r.getCreatedAt() != null
                        && !r.getCreatedAt().isBefore(prevStartDt)
                        && !r.getCreatedAt().isAfter(prevEndDt))
                .collect(Collectors.toList());

        double avg = inWeek.isEmpty() ? 0 : inWeek.stream().mapToInt(Review::getRating).average().orElse(0);
        double prevAvg = prevWeek.isEmpty() ? 0 : prevWeek.stream().mapToInt(Review::getRating).average().orElse(0);
        long newReports = inWeek.stream().filter(r -> Boolean.TRUE.equals(r.getSensitiveHit())).count();
        long sensitiveHits = inWeek.stream().filter(r -> Boolean.TRUE.equals(r.getSensitiveHit())).count();
        List<Review> negatives = inWeek.stream().filter(r -> r.getRating() <= 2).collect(Collectors.toList());
        long negativeClosed = negatives.stream().filter(r -> "CLOSED".equals(r.getHandleStatus())).count();
        double closeRate = negatives.isEmpty() ? 100.0 : Math.round((double) negativeClosed / negatives.size() * 1000) / 10.0;

        WeeklyReport report = weeklyReportRepository.findByWeekStart(weekStart).orElse(new WeeklyReport());
        report.setWeekStart(weekStart);
        report.setWeekEnd(weekEnd);
        report.setWeekLabel(weekStart.toString() + " ~ " + weekEnd.toString());
        report.setReviewCount(inWeek.size());
        report.setAvgRating(Math.round(avg * 10.0) / 10.0);
        report.setPrevAvgRating(Math.round(prevAvg * 10.0) / 10.0);
        report.setNewReports((int) newReports);
        report.setSensitiveHits((int) sensitiveHits);
        report.setNegativeCount(negatives.size());
        report.setNegativeClosed((int) negativeClosed);
        report.setCloseRate(closeRate);
        report.setSummary(buildSummary(inWeek.size(), avg, prevAvg, newReports, negativeClosed, negatives.size()));

        return weeklyReportRepository.save(report);
    }

    public WeeklyReport generateCurrentWeek() {
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return generateWeeklyReport(weekStart);
    }

    public String exportWeeklyReportMarkdown(Long reportId) {
        WeeklyReport r = weeklyReportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("周报不存在"));
        StringBuilder sb = new StringBuilder();
        sb.append("# 评价运营周报（").append(r.getWeekLabel()).append("）\n\n");
        sb.append("## 核心指标\n\n");
        sb.append("- 评价总量：").append(r.getReviewCount()).append(" 条\n");
        sb.append("- 平均评分：").append(r.getAvgRating()).append(" 分");
        if (r.getPrevAvgRating() != null) {
            double diff = r.getAvgRating() - r.getPrevAvgRating();
            sb.append("（较上周 ").append(diff >= 0 ? "+" : "").append(String.format("%.1f", diff)).append("）");
        }
        sb.append("\n");
        sb.append("- 新增举报：").append(r.getNewReports()).append(" 条\n");
        sb.append("- 敏感词命中：").append(r.getSensitiveHits()).append(" 次\n");
        sb.append("- 差评数量：").append(r.getNegativeCount()).append(" 条\n");
        sb.append("- 差评闭环率：").append(r.getCloseRate()).append("%\n\n");
        sb.append("## 总结\n\n");
        sb.append(r.getSummary() != null ? r.getSummary() : "无");
        return sb.toString();
    }

    private String buildSummary(int count, double avg, double prevAvg, long reports,
                                long negClosed, int negTotal) {
        StringBuilder sb = new StringBuilder();
        sb.append("本周共收到评价 ").append(count).append(" 条，");
        sb.append("平均分 ").append(String.format("%.1f", avg));
        if (prevAvg > 0) {
            double diff = avg - prevAvg;
            sb.append(diff >= 0 ? "，环比上升 " : "，环比下降 ").append(String.format("%.1f", Math.abs(diff))).append(" 分");
        }
        sb.append("。");
        if (reports > 0) sb.append("敏感词命中 ").append(reports).append(" 次，已进入审核流程。");
        if (negTotal > 0) {
            sb.append("差评 ").append(negTotal).append(" 条，已闭环 ").append(negClosed).append(" 条。");
        }
        return sb.toString();
    }
}
