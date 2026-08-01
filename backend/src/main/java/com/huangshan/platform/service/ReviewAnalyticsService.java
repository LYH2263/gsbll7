package com.huangshan.platform.service;

import com.huangshan.platform.dto.HandleRequest;
import com.huangshan.platform.entity.*;
import com.huangshan.platform.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewAnalyticsService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewReportRepository reviewReportRepository;

    @Autowired
    private AttractionRepository attractionRepository;

    @Autowired
    private UserRepository userRepository;

    private double round1(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private double avgOf(List<Review> reviews) {
        return reviews.stream().mapToInt(Review::getRating).average().orElse(0);
    }

    // ---------------- 1) 运营总览 ----------------

    /**
     * 总览统计口径：评价量按「提交」统计（全部状态），平均分/标签占比按「已通过」统计。
     */
    public Map<String, Object> overview(int days) {
        LocalDateTime from = LocalDate.now().minusDays(days - 1L).atStartOfDay();
        List<Review> all = reviewRepository.findAll();
        List<Review> inRange = all.stream()
                .filter(r -> !r.getCreatedAt().isBefore(from))
                .collect(Collectors.toList());
        List<Review> approved = inRange.stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .collect(Collectors.toList());

        // 趋势：每日评价量 + 每日平均分（已通过）
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            List<Review> dayAll = inRange.stream()
                    .filter(r -> r.getCreatedAt().toLocalDate().equals(day))
                    .collect(Collectors.toList());
            List<Review> dayApproved = dayAll.stream()
                    .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                    .collect(Collectors.toList());
            Map<String, Object> point = new HashMap<>();
            point.put("date", day.format(DATE_FMT));
            point.put("count", dayAll.size());
            point.put("avg", round1(avgOf(dayApproved)));
            trend.add(point);
        }

        // 各标签评价占比（范围内已通过）
        Map<String, Long> tagCount = new LinkedHashMap<>();
        for (String tag : ReviewAdminService.ALLOWED_TAGS) {
            tagCount.put(tag, 0L);
        }
        approved.forEach(r -> {
            if (r.getTags() != null && !r.getTags().isEmpty()) {
                for (String tag : r.getTags().split(",")) {
                    tagCount.computeIfPresent(tag, (k, v) -> v + 1);
                }
            }
        });
        List<Map<String, Object>> tagDistribution = tagCount.entrySet().stream()
                .map(e -> {
                    Map<String, Object> item = new HashMap<String, Object>();
                    item.put("tag", e.getKey());
                    item.put("count", e.getValue());
                    return item;
                })
                .collect(Collectors.toList());

        long positive = approved.stream().filter(r -> r.getRating() >= 4).count();

        Map<String, Object> result = new HashMap<>();
        result.put("trend", trend);
        result.put("totalCount", inRange.size());
        result.put("avgRating", round1(avgOf(approved)));
        result.put("positiveRate", approved.isEmpty() ? 0 : round1(positive * 100.0 / approved.size()));
        result.put("pendingBacklog", all.stream().filter(r -> Review.STATUS_PENDING.equals(r.getStatus())).count());
        result.put("reportPending", reviewReportRepository.findAll().stream()
                .filter(r -> ReviewReport.STATUS_PENDING.equals(r.getStatus())).count());
        result.put("sensitiveHits", inRange.stream()
                .filter(r -> r.getSensitiveHit() != null && !r.getSensitiveHit().isEmpty()).count());
        result.put("tagDistribution", tagDistribution);
        return result;
    }

    // ---------------- 2) 景点口碑排行 ----------------

    /**
     * 口碑排行（仅统计已通过评价）。
     * dimension: avg 平均分 / count 评价量 / positive 好评率（评分>=4）
     * order: top / bottom
     */
    public List<Map<String, Object>> ranking(LocalDateTime startTime, LocalDateTime endTime,
                                             String dimension, String order, int limit) {
        Map<Long, List<Review>> byAttraction = reviewRepository.findAll().stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .filter(r -> startTime == null || !r.getCreatedAt().isBefore(startTime))
                .filter(r -> endTime == null || !r.getCreatedAt().isAfter(endTime))
                .collect(Collectors.groupingBy(Review::getAttractionId));

        List<Map<String, Object>> list = new ArrayList<>();
        byAttraction.forEach((attractionId, reviews) -> {
            long positive = reviews.stream().filter(r -> r.getRating() >= 4).count();
            Map<String, Object> item = new HashMap<String, Object>();
            item.put("attractionId", attractionId);
            item.put("attractionName", attractionRepository.findById(attractionId)
                    .map(Attraction::getName).orElse("未知景点"));
            item.put("count", reviews.size());
            item.put("avg", round1(avgOf(reviews)));
            item.put("positiveRate", round1(positive * 100.0 / reviews.size()));
            item.put("lowCount", reviews.stream().filter(r -> r.getRating() <= 2).count());
            list.add(item);
        });

        String key = switch (dimension == null ? "avg" : dimension) {
            case "count" -> "count";
            case "positive" -> "positiveRate";
            default -> "avg";
        };
        Comparator<Map<String, Object>> comparator = Comparator.comparingDouble(
                m -> ((Number) m.get(key)).doubleValue());
        if (!"bottom".equals(order)) {
            comparator = comparator.reversed();
        }
        return list.stream().sorted(comparator).limit(Math.max(limit, 1)).collect(Collectors.toList());
    }

    // ---------------- 3) 差评治理闭环 ----------------

    /** 差评列表（评分<=2），可按治理状态筛选 */
    public List<Review> negativeReviews(String handleStatus) {
        return reviewRepository.findAll().stream()
                .filter(r -> r.getRating() <= 2)
                .filter(r -> handleStatus == null || handleStatus.isEmpty()
                        || handleStatus.equals(r.getHandleStatus() == null ? "TODO" : r.getHandleStatus()))
                .sorted(Comparator.comparing(Review::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    /** 差评处理：分配处理人、备注、状态；可联动隐藏（与第 2 轮隐藏能力打通） */
    public Review updateHandling(Long id, HandleRequest request) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        String status = request.getHandleStatus();
        if (!List.of("TODO", "DOING", "DONE").contains(status)) {
            throw new IllegalArgumentException("非法的治理状态");
        }
        review.setHandler(request.getAssignee() == null ? "" : request.getAssignee().trim());
        review.setHandleNote(request.getNote() == null ? "" : request.getNote().trim());
        review.setHandleStatus(status);
        review.setHandleTime(LocalDateTime.now());
        if (Boolean.TRUE.equals(request.getAlsoHide())) {
            review.setStatus(Review.STATUS_HIDDEN);
        }
        return reviewRepository.save(review);
    }

    // ---------------- 4) 自动周报 ----------------

    /** 计算某自然周（周一为起点）的周报数据 */
    public Map<String, Object> weeklyReport(LocalDate weekStart) {
        LocalDateTime from = weekStart.atStartOfDay();
        LocalDateTime to = weekStart.plusDays(6).atTime(LocalTime.MAX);
        LocalDate prevWeekStart = weekStart.minusWeeks(1);

        List<Review> all = reviewRepository.findAll();
        List<Review> weekAll = all.stream()
                .filter(r -> !r.getCreatedAt().isBefore(from) && !r.getCreatedAt().isAfter(to))
                .collect(Collectors.toList());
        List<Review> weekApproved = weekAll.stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .collect(Collectors.toList());
        List<Review> prevApproved = all.stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .filter(r -> !r.getCreatedAt().isBefore(prevWeekStart.atStartOfDay())
                        && r.getCreatedAt().isBefore(from))
                .collect(Collectors.toList());

        double avg = round1(avgOf(weekApproved));
        Double avgChange = prevApproved.isEmpty() || weekApproved.isEmpty()
                ? null : round1(avg - round1(avgOf(prevApproved)));

        List<Review> negative = weekAll.stream().filter(r -> r.getRating() <= 2).collect(Collectors.toList());
        long closed = negative.stream().filter(r -> "DONE".equals(r.getHandleStatus())).count();

        Map<String, Object> report = new HashMap<>();
        report.put("weekStart", weekStart.format(DATE_FMT));
        report.put("weekEnd", weekStart.plusDays(6).format(DATE_FMT));
        report.put("reviewCount", weekAll.size());
        report.put("avgRating", avg);
        report.put("avgChange", avgChange);
        report.put("newReports", reviewReportRepository.findAll().stream()
                .filter(r -> !r.getCreatedAt().isBefore(from) && !r.getCreatedAt().isAfter(to)).count());
        report.put("sensitiveHits", weekAll.stream()
                .filter(r -> r.getSensitiveHit() != null && !r.getSensitiveHit().isEmpty()).count());
        report.put("negativeTotal", negative.size());
        report.put("negativeClosed", closed);
        report.put("closedRate", negative.isEmpty() ? null : round1(closed * 100.0 / negative.size()));
        return report;
    }

    /** 历史周报列表（最近 N 周，新→旧） */
    public List<Map<String, Object>> weeklyReports(int weeks) {
        LocalDate currentWeekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<Map<String, Object>> reports = new ArrayList<>();
        for (int i = 0; i < weeks; i++) {
            reports.add(weeklyReport(currentWeekStart.minusWeeks(i)));
        }
        return reports;
    }

    /** 导出周报 Markdown */
    public String weeklyMarkdown(LocalDate weekStart) {
        Map<String, Object> r = weeklyReport(weekStart);
        String change = r.get("avgChange") == null ? "—"
                : (((double) r.get("avgChange")) >= 0 ? "+" : "") + r.get("avgChange");
        String closedRate = r.get("closedRate") == null ? "—" : r.get("closedRate") + "%";
        return "# 黄山旅游平台评价运营周报\n\n"
                + "**统计周期：** " + r.get("weekStart") + " ~ " + r.get("weekEnd") + "\n\n"
                + "| 指标 | 数值 |\n"
                + "| --- | --- |\n"
                + "| 评价量 | " + r.get("reviewCount") + " |\n"
                + "| 平均评分 | " + r.get("avgRating") + " |\n"
                + "| 均分环比 | " + change + " |\n"
                + "| 新增举报 | " + r.get("newReports") + " |\n"
                + "| 敏感词命中/进审 | " + r.get("sensitiveHits") + " |\n"
                + "| 差评总量 | " + r.get("negativeTotal") + " |\n"
                + "| 差评闭环 | " + r.get("negativeClosed") + " |\n"
                + "| 差评闭环率 | " + closedRate + " |\n";
    }

    // ---------------- 5) 种子数据 ----------------

    /** 演示种子：仅在评价表为空时生成，保证看板与排行不为空图 */
    public boolean seedDemoData() {
        if (reviewRepository.count() > 0) {
            return false;
        }
        List<Attraction> attractions = attractionRepository.findAll();
        if (attractions.isEmpty()) {
            return false;
        }
        Long userId = userRepository.findAll().stream().findFirst().map(u -> u.getId()).orElse(1L);
        Random random = new Random(42);
        String[] usernames = {"traveler01", "hiker_pro", "mountain_fan", "yunhai", "photo_lee", "wanderer"};
        String[] goodContents = {"风景绝美，云海震撼，不虚此行！", "体验很好，索道排队时间不长。", "日出太美了，强烈推荐！", "服务很贴心，下次还来。"};
        String[] midContents = {"景色不错但人太多了。", "整体还行，山上物价偏高。"};
        String[] lowContents = {"排队两小时体验很差。", "天气不好啥也看不到，餐饮又贵又难吃。"};
        String[] sensitiveContents = {"黄牛说有内部票，别买贵了。", "有人电话诈骗说退票，大家小心。"};
        String[] tags = {"风景", "交通", "餐饮", "服务"};

        List<Review> seeds = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            Attraction attraction = attractions.get(random.nextInt(attractions.size()));
            Review r = new Review();
            r.setAttractionId(attraction.getId());
            r.setUserId(userId);
            r.setUsername(usernames[random.nextInt(usernames.length)]);
            LocalDateTime createdAt = LocalDateTime.now()
                    .minusDays(random.nextInt(45))
                    .minusHours(random.nextInt(12));
            r.setCreatedAt(createdAt);

            int bucket = random.nextInt(100);
            if (bucket < 62) { // 好评
                r.setRating(4 + random.nextInt(2));
                r.setContent(goodContents[random.nextInt(goodContents.length)]);
                r.setStatus(Review.STATUS_APPROVED);
            } else if (bucket < 74) { // 中评
                r.setRating(3);
                r.setContent(midContents[random.nextInt(midContents.length)]);
                r.setStatus(Review.STATUS_APPROVED);
            } else if (bucket < 86) { // 差评
                r.setRating(1 + random.nextInt(2));
                r.setContent(lowContents[random.nextInt(lowContents.length)]);
                r.setStatus(Review.STATUS_APPROVED);
            } else if (bucket < 94) { // 敏感词命中 → 待审
                r.setRating(2 + random.nextInt(3));
                r.setContent(sensitiveContents[random.nextInt(sensitiveContents.length)]);
                r.setStatus(Review.STATUS_PENDING);
                r.setSensitiveHit(r.getContent().contains("黄牛") ? "黄牛" : "诈骗");
            } else { // 已隐藏
                r.setRating(1 + random.nextInt(2));
                r.setContent(lowContents[random.nextInt(lowContents.length)]);
                r.setStatus(Review.STATUS_HIDDEN);
            }

            // 已通过评价随机打标签
            if (Review.STATUS_APPROVED.equals(r.getStatus())) {
                List<String> picked = new ArrayList<>();
                for (String tag : tags) {
                    if (random.nextInt(100) < 30) {
                        picked.add(tag);
                    }
                }
                if (!picked.isEmpty()) {
                    r.setTags(String.join(",", picked));
                }
                // 部分好评带官方回复
                if (r.getRating() >= 4 && random.nextInt(100) < 40) {
                    r.setOfficialReply("尊敬的游客，感谢您的认可与好评！黄山风景区期待您的再次光临！");
                    r.setReplyTime(createdAt.plusHours(5));
                }
            }

            // 部分差评带治理记录
            if (r.getRating() <= 2 && random.nextInt(100) < 60) {
                r.setHandler("运营-小李");
                r.setHandleNote("已电话联系游客致歉并赠送索道券，游客表示认可。");
                r.setHandleStatus(random.nextBoolean() ? "DONE" : "DOING");
                r.setHandleTime(createdAt.plusDays(1));
            }
            seeds.add(r);
        }
        reviewRepository.saveAll(seeds);

        // 举报种子
        List<Review> approved = seeds.stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .collect(Collectors.toList());
        List<ReviewReport> reports = new ArrayList<>();
        for (int i = 0; i < Math.min(5, approved.size()); i++) {
            Review target = approved.get(i * 3);
            ReviewReport report = new ReviewReport();
            report.setReviewId(target.getId());
            report.setReporter(usernames[(i + 1) % usernames.length]);
            report.setReason(i % 2 == 0 ? "垃圾广告" : "不实信息");
            report.setDetail("疑似违规内容，请核实。");
            report.setStatus(i < 3 ? ReviewReport.STATUS_PENDING : ReviewReport.STATUS_REJECTED);
            report.setCreatedAt(LocalDateTime.now().minusDays(random.nextInt(30)));
            reports.add(report);
        }
        reviewReportRepository.saveAll(reports);
        return true;
    }
}
