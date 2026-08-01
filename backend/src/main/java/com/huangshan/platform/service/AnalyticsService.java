package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final List<String> TAGS = List.of("风景", "交通", "餐饮", "服务", "住宿", "性价比");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private ReviewReportRepository reportRepository;

    // ---------- Overview dashboard ----------
    public Map<String, Object> overview(int days) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(days - 1L).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime prevStart = start.minusDays(days);
        LocalDateTime prevEnd = start.minusSeconds(1);

        List<Review> all = reviewRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(start, end);
        List<Review> prevAll = reviewRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(prevStart, prevEnd);

        long total = all.size();
        double avg = all.stream().mapToInt(Review::getRating).average().orElse(0.0);
        double prevAvg = prevAll.stream().mapToInt(Review::getRating).average().orElse(0.0);
        long pending = all.stream().filter(r -> "PENDING".equals(r.getStatus())).count();
        long sensitiveTotal = all.stream().filter(r -> Boolean.TRUE.equals(r.getSensitiveHit())).count();
        long sensitiveIntoReview = all.stream()
                .filter(r -> Boolean.TRUE.equals(r.getSensitiveHit()) && "PENDING".equals(r.getStatus())).count();

        List<ReviewReport> reports = reportRepository.findAll();
        long reportPending = reports.stream().filter(r -> "PENDING".equals(r.getStatus()))
                .filter(r -> !r.getCreatedAt().isBefore(start)).count();
        long newReports = reports.stream().filter(r -> !r.getCreatedAt().isBefore(start)).count();

        // daily trend
        Map<String, Integer> countByDate = new TreeMap<>();
        Map<String, int[]> ratingSumByDate = new TreeMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = start.toLocalDate().plusDays(i);
            countByDate.put(d.format(DATE), 0);
            ratingSumByDate.put(d.format(DATE), new int[]{0, 0}); // sum, count
        }
        for (Review r : all) {
            String key = r.getCreatedAt().format(DATE);
            if (countByDate.containsKey(key)) {
                countByDate.merge(key, 1, Integer::sum);
                int[] sc = ratingSumByDate.get(key);
                sc[0] += r.getRating();
                sc[1] += 1;
            }
        }
        List<String> trendDates = new ArrayList<>(countByDate.keySet());
        List<Integer> trendCounts = trendDates.stream().map(countByDate::get).toList();
        List<Double> trendAverages = trendDates.stream().map(k -> {
            int[] sc = ratingSumByDate.get(k);
            return sc[1] == 0 ? 0.0 : Math.round(sc[0] * 10.0 / sc[1]) / 10.0;
        }).toList();

        // tag distribution (approved only for public share)
        Map<String, Integer> tagCount = new LinkedHashMap<>();
        TAGS.forEach(t -> tagCount.put(t, 0));
        long taggedReviews = all.stream().filter(r -> "APPROVED".equals(r.getStatus()))
                .filter(r -> r.getTags() != null && !r.getTags().isBlank()).count();
        for (Review r : all) {
            if (!"APPROVED".equals(r.getStatus())) continue;
            if (r.getTags() == null) continue;
            for (String t : r.getTags().split(",")) {
                String tag = t.trim();
                if (tagCount.containsKey(tag)) tagCount.merge(tag, 1, Integer::sum);
            }
        }
        List<Map<String, Object>> tagDistribution = new ArrayList<>();
        for (Map.Entry<String, Integer> e : tagCount.entrySet()) {
            double ratio = taggedReviews == 0 ? 0.0 : Math.round(e.getValue() * 1000.0 / taggedReviews) / 10.0;
            tagDistribution.add(Map.of("tag", e.getKey(), "count", e.getValue(), "ratio", ratio));
        }

        // rating distribution
        Map<Integer, Long> ratingDist = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) ratingDist.put(i, 0L);
        for (Review r : all) ratingDist.merge(r.getRating(), 1L, Long::sum);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", days);
        result.put("totalReviews", total);
        result.put("averageRating", Math.round(avg * 10.0) / 10.0);
        result.put("averageChange", Math.round((avg - prevAvg) * 10.0) / 10.0);
        result.put("pendingCount", pending);
        result.put("reportPendingCount", reportPending);
        result.put("newReportCount", newReports);
        result.put("sensitiveHitCount", sensitiveTotal);
        result.put("sensitiveIntoReviewCount", sensitiveIntoReview);
        result.put("trendDates", trendDates);
        result.put("trendCounts", trendCounts);
        result.put("trendAverages", trendAverages);
        result.put("tagDistribution", tagDistribution);
        result.put("ratingDistribution", ratingDist);
        return result;
    }

    // ---------- Attraction ranking ----------
    public List<Map<String, Object>> ranking(String startDate, String endDate, String sort) {
        LocalDateTime start = parseStart(startDate);
        LocalDateTime end = parseEnd(endDate);
        List<Review> all = reviewRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(start, end);

        Map<Long, List<Review>> byAttraction = all.stream()
                .collect(Collectors.groupingBy(Review::getAttractionId));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<Long, List<Review>> e : byAttraction.entrySet()) {
            List<Review> list = e.getValue();
            Review first = list.get(0);
            double avg = list.stream().mapToInt(Review::getRating).average().orElse(0.0);
            long good = list.stream().filter(r -> r.getRating() >= 4).count();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("attractionId", e.getKey());
            row.put("attractionName", first.getAttractionName());
            row.put("attractionImage", first.getAttractionImage());
            row.put("reviewCount", list.size());
            row.put("averageRating", Math.round(avg * 10.0) / 10.0);
            row.put("goodRate", list.isEmpty() ? 0.0 : Math.round(good * 1000.0 / list.size()) / 10.0);
            rows.add(row);
        }

        Comparator<Map<String, Object>> cmp;
        if ("count".equals(sort)) {
            cmp = Comparator.comparingInt((Map<String, Object> m) -> (int) m.get("reviewCount")).reversed();
        } else if ("goodRate".equals(sort)) {
            cmp = Comparator.comparingDouble((Map<String, Object> m) -> (double) m.get("goodRate")).reversed();
        } else {
            cmp = Comparator.comparingDouble((Map<String, Object> m) -> (double) m.get("averageRating")).reversed();
        }
        rows.sort(cmp);
        return rows;
    }

    // ---------- Negative reviews governance ----------
    public List<Map<String, Object>> negativeReviews(String startDate, String endDate, String closureStatus) {
        LocalDateTime start = parseStart(startDate);
        LocalDateTime end = parseEnd(endDate);
        List<Review> low = reviewRepository
                .findByRatingLessThanEqualAndCreatedAtBetweenOrderByCreatedAtDesc(2, start, end);
        return low.stream()
                .filter(r -> closureStatus == null || closureStatus.isBlank()
                        || closureStatus.equals(r.getClosureStatus() == null ? "PENDING" : r.getClosureStatus()))
                .map(this::toReviewMap)
                .toList();
    }

    @Transactional
    public Review assignClosure(Long id, String assignee, String closureStatus, String closureRemark,
                                Boolean syncHide, String hiddenReason) {
        Review r = reviewRepository.findById(id).orElseThrow(() -> new RuntimeException("差评不存在"));
        if (r.getRating() > 2) {
            throw new RuntimeException("仅评分≤2的差评可进入治理闭环");
        }
        if (assignee != null) r.setAssignee(assignee);
        if (closureStatus != null) r.setClosureStatus(closureStatus);
        if (closureRemark != null) r.setClosureRemark(closureRemark);
        if ("CLOSED".equals(closureStatus)) {
            r.setClosedAt(LocalDateTime.now());
            if (Boolean.TRUE.equals(syncHide)) {
                r.setStatus("HIDDEN");
                r.setHiddenReason(hiddenReason);
            }
        }
        return reviewRepository.save(r);
    }

    // ---------- Weekly report ----------
    public List<Map<String, Object>> weeklyReports() {
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            LocalDate weekStart = today.minusWeeks(i).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            list.add(buildWeeklyReport(weekStart));
        }
        return list;
    }

    public Map<String, Object> weeklyReport(String weekStartStr) {
        LocalDate weekStart = LocalDate.parse(weekStartStr, DATE)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return buildWeeklyReport(weekStart);
    }

    private Map<String, Object> buildWeeklyReport(LocalDate weekStart) {
        LocalDate weekEnd = weekStart.plusDays(6);
        LocalDateTime start = weekStart.atStartOfDay();
        LocalDateTime end = weekEnd.atTime(23, 59, 59);

        List<Review> all = reviewRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(start, end);
        double avg = all.stream().mapToInt(Review::getRating).average().orElse(0.0);
        long total = all.size();
        long good = all.stream().filter(r -> r.getRating() >= 4).count();
        long sensitive = all.stream().filter(r -> Boolean.TRUE.equals(r.getSensitiveHit())).count();
        long newReports = reportRepository.findAll().stream()
                .filter(r -> !r.getCreatedAt().isBefore(start) && !r.getCreatedAt().isAfter(end)).count();

        // closure rate of low reviews in this week (closed / total low)
        List<Review> low = all.stream().filter(r -> r.getRating() <= 2).toList();
        long closed = low.stream().filter(r -> "CLOSED".equals(r.getClosureStatus())).count();
        double closureRate = low.isEmpty() ? 100.0 : Math.round(closed * 1000.0 / low.size()) / 10.0;

        // previous week average change
        LocalDateTime prevStart = start.minusWeeks(1);
        LocalDateTime prevEnd = start.minusSeconds(1);
        List<Review> prevAll = reviewRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(prevStart, prevEnd);
        double prevAvg = prevAll.stream().mapToInt(Review::getRating).average().orElse(0.0);

        Map<Long, List<Review>> byAttraction = all.stream().collect(Collectors.groupingBy(Review::getAttractionId));
        List<Map<String, Object>> ranking = byAttraction.entrySet().stream().map(e -> {
            List<Review> list = e.getValue();
            double a = list.stream().mapToInt(Review::getRating).average().orElse(0.0);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("attractionName", list.get(0).getAttractionName());
            m.put("reviewCount", list.size());
            m.put("averageRating", Math.round(a * 10.0) / 10.0);
            return m;
        }).sorted((x, y) -> Double.compare((double) y.get("averageRating"), (double) x.get("averageRating"))).toList();

        String markdown = buildWeeklyMarkdown(weekStart, weekEnd, total, avg, prevAvg,
                newReports, sensitive, closureRate, low.size(), ranking);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("weekStart", weekStart.format(DATE));
        result.put("weekEnd", weekEnd.format(DATE));
        result.put("totalReviews", total);
        result.put("averageRating", Math.round(avg * 10.0) / 10.0);
        result.put("averageChange", Math.round((avg - prevAvg) * 10.0) / 10.0);
        result.put("newReportCount", newReports);
        result.put("sensitiveHitCount", sensitive);
        result.put("negativeCount", low.size());
        result.put("closureRate", closureRate);
        result.put("ranking", ranking);
        result.put("markdown", markdown);
        return result;
    }

    private String buildWeeklyMarkdown(LocalDate ws, LocalDate we, long total, double avg, double prevAvg,
                                       long newReports, long sensitive, double closureRate, long negCount,
                                       List<Map<String, Object>> ranking) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 黄山旅游平台评价周报\n\n");
        sb.append(String.format("**统计周期**：%s ~ %s\n\n", ws.format(DATE), we.format(DATE)));
        sb.append("## 核心指标\n\n");
        sb.append("| 指标 | 数值 |\n| --- | --- |\n");
        sb.append(String.format("| 评价总量 | %d |\n", total));
        sb.append(String.format("| 平均评分 | %.1f（环比 %+.1f） |\n", avg, avg - prevAvg));
        sb.append(String.format("| 新增举报 | %d |\n", newReports));
        sb.append(String.format("| 敏感词命中 | %d |\n", sensitive));
        sb.append(String.format("| 差评数量 | %d |\n", negCount));
        sb.append(String.format("| 差评闭环率 | %.1f%% |\n\n", closureRate));
        sb.append("## 景点口碑排行\n\n");
        sb.append("| 景点 | 评价量 | 平均分 |\n| --- | --- | --- |\n");
        for (Map<String, Object> r : ranking) {
            sb.append(String.format("| %s | %d | %.1f |\n",
                    r.get("attractionName"), r.get("reviewCount"), r.get("averageRating")));
        }
        return sb.toString();
    }

    private Map<String, Object> toReviewMap(Review r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("attractionId", r.getAttractionId());
        m.put("attractionName", r.getAttractionName());
        m.put("attractionImage", r.getAttractionImage());
        m.put("username", r.getUsername());
        m.put("orderNo", r.getOrderNo());
        m.put("rating", r.getRating());
        m.put("content", r.getContent());
        m.put("tags", splitTags(r.getTags()));
        m.put("status", r.getStatus());
        m.put("sensitiveHit", Boolean.TRUE.equals(r.getSensitiveHit()));
        m.put("matchedWords", splitTags(r.getMatchedWords()));
        m.put("closureStatus", r.getClosureStatus() == null ? "PENDING" : r.getClosureStatus());
        m.put("assignee", r.getAssignee());
        m.put("closureRemark", r.getClosureRemark());
        m.put("closedAt", r.getClosedAt() != null ? r.getClosedAt().format(DT) : null);
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().format(DT) : null);
        return m;
    }

    private List<String> splitTags(String tags) {
        if (tags == null || tags.isBlank()) return Collections.emptyList();
        return Arrays.stream(tags.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
    }

    private LocalDateTime parseStart(String d) {
        if (d == null || d.isBlank()) return LocalDateTime.now().minusDays(30);
        return LocalDate.parse(d, DATE).atStartOfDay();
    }

    private LocalDateTime parseEnd(String d) {
        if (d == null || d.isBlank()) return LocalDateTime.now();
        return LocalDate.parse(d, DATE).atTime(23, 59, 59);
    }
}
