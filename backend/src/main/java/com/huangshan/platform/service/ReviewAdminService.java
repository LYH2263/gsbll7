package com.huangshan.platform.service;

import com.huangshan.platform.entity.*;
import com.huangshan.platform.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewAdminService {

    /** 允许的评价标签 */
    public static final List<String> ALLOWED_TAGS = List.of("风景", "交通", "餐饮", "服务");

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private AttractionRepository attractionRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ReviewReportRepository reviewReportRepository;

    @Autowired
    private ReplyTemplateRepository replyTemplateRepository;

    @Autowired
    private SensitiveWordRepository sensitiveWordRepository;

    @Autowired
    private IncentiveService incentiveService;

    /**
     * 审核工作台分页查询：按景点、评分、状态、标签、时间范围筛选。
     */
    public Map<String, Object> queryReviews(Long attractionId, Integer rating, String status,
                                            String tag, LocalDateTime startTime, LocalDateTime endTime,
                                            int page, int size) {
        List<Review> filtered = reviewRepository.findAll().stream()
                .filter(r -> attractionId == null || attractionId.equals(r.getAttractionId()))
                .filter(r -> rating == null || rating.equals(r.getRating()))
                .filter(r -> status == null || status.isEmpty() || status.equals(r.getStatus()))
                .filter(r -> tag == null || tag.isEmpty()
                        || (r.getTags() != null && Arrays.asList(r.getTags().split(",")).contains(tag)))
                .filter(r -> startTime == null || !r.getCreatedAt().isBefore(startTime))
                .filter(r -> endTime == null || !r.getCreatedAt().isAfter(endTime))
                .sorted(Comparator.comparing(Review::getCreatedAt).reversed())
                .collect(Collectors.toList());

        int total = filtered.size();
        int from = Math.min(Math.max(page - 1, 0) * size, total);
        int to = Math.min(from + size, total);

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("page", page);
        result.put("size", size);
        result.put("list", filtered.subList(from, to).stream().map(this::toAdminView).collect(Collectors.toList()));
        return result;
    }

    /** 管理端视图：补充景点名称与关联订单信息 */
    private Map<String, Object> toAdminView(Review review) {
        Map<String, Object> view = new HashMap<>();
        view.put("review", review);
        view.put("attractionName", attractionRepository.findById(review.getAttractionId())
                .map(Attraction::getName).orElse("未知景点"));
        view.put("hasOrder", bookingRepository.existsByUserIdAndItemIdAndItemType(
                review.getUserId(), review.getAttractionId(), "ATTRACTION"));
        return view;
    }

    private void checkStatus(String status) {
        if (!List.of(Review.STATUS_PENDING, Review.STATUS_APPROVED, Review.STATUS_HIDDEN).contains(status)) {
            throw new IllegalArgumentException("非法的评价状态");
        }
    }

    /** 单条通过/隐藏 */
    public Review updateStatus(Long id, String status) {
        checkStatus(status);
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setStatus(status);
        Review saved = reviewRepository.save(review);
        grantApprovedPoints(saved);
        return saved;
    }

    /** 批量通过/隐藏 */
    public int batchUpdateStatus(List<Long> ids, String status) {
        checkStatus(status);
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("请先选择评价");
        }
        List<Review> reviews = reviewRepository.findAllById(ids);
        reviews.forEach(r -> r.setStatus(status));
        reviewRepository.saveAll(reviews).forEach(this::grantApprovedPoints);
        return reviews.size();
    }

    /** 评价通过 → 发放积分（幂等） */
    private void grantApprovedPoints(Review review) {
        if (Review.STATUS_APPROVED.equals(review.getStatus())) {
            incentiveService.grantPoints(review.getUsername(),
                    IncentiveService.POINTS_REVIEW_APPROVED, PointsRecord.REASON_REVIEW_APPROVED, review.getId());
        }
    }

    /** 官方回复：仅审核通过的评价可回复 */
    public Review reply(Long id, String content) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!Review.STATUS_APPROVED.equals(review.getStatus())) {
            throw new IllegalStateException("仅审核通过的评价可以官方回复");
        }
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("回复内容不能为空");
        }
        review.setOfficialReply(content.trim());
        review.setReplyTime(LocalDateTime.now());
        Review saved = reviewRepository.save(review);
        // 官方回复 → 通知评价作者
        incentiveService.notify(review.getUsername(), Notification.TYPE_REPLY,
                "您的评价收到官方回复",
                "您在「" + attractionRepository.findById(review.getAttractionId())
                        .map(Attraction::getName).orElse("未知景点")
                        + "」的评价收到了官方回复：" + saved.getOfficialReply(), review.getId());
        return saved;
    }

    /** 评价打标签（多选） */
    public Review updateTags(Long id, List<String> tags) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        List<String> valid = (tags == null ? List.<String>of() : tags).stream()
                .filter(ALLOWED_TAGS::contains)
                .distinct()
                .collect(Collectors.toList());
        review.setTags(String.join(",", valid));
        return reviewRepository.save(review);
    }

    /** 导出评价数据 CSV（带 BOM，Excel 可直接打开中文） */
    public String exportCsv(Long attractionId, Integer rating, String status,
                            String tag, LocalDateTime startTime, LocalDateTime endTime) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) queryReviews(
                attractionId, rating, status, tag, startTime, endTime, 1, Integer.MAX_VALUE).get("list");

        StringBuilder sb = new StringBuilder("﻿");
        sb.append("评价ID,景点,用户,评分,状态,标签,评价内容,官方回复,评价时间\n");
        for (Map<String, Object> view : list) {
            Review r = (Review) view.get("review");
            sb.append(r.getId()).append(',')
                    .append(csv(view.get("attractionName"))).append(',')
                    .append(csv(r.getUsername())).append(',')
                    .append(r.getRating()).append(',')
                    .append(csv(r.getStatus())).append(',')
                    .append(csv(r.getTags())).append(',')
                    .append(csv(r.getContent())).append(',')
                    .append(csv(r.getOfficialReply())).append(',')
                    .append(r.getCreatedAt() == null ? "" : r.getCreatedAt().format(TIME_FMT))
                    .append('\n');
        }
        return sb.toString();
    }

    private String csv(Object value) {
        String s = value == null ? "" : value.toString();
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    // ---------------- 举报处理 ----------------

    public List<Map<String, Object>> listReports(String status) {
        List<ReviewReport> reports = (status == null || status.isEmpty())
                ? reviewReportRepository.findAllByOrderByCreatedAtDesc()
                : reviewReportRepository.findByStatusOrderByCreatedAtDesc(status);
        return reports.stream().map(report -> {
            Map<String, Object> view = new HashMap<>();
            view.put("report", report);
            Review review = reviewRepository.findById(report.getReviewId()).orElse(null);
            view.put("review", review);
            view.put("attractionName", review == null ? "未知景点"
                    : attractionRepository.findById(review.getAttractionId()).map(Attraction::getName).orElse("未知景点"));
            return view;
        }).collect(Collectors.toList());
    }

    /** 驳回举报 */
    public ReviewReport rejectReport(Long reportId) {
        ReviewReport report = reviewReportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("举报不存在"));
        report.setStatus(ReviewReport.STATUS_REJECTED);
        report.setHandledAt(LocalDateTime.now());
        ReviewReport saved = reviewReportRepository.save(report);
        incentiveService.notify(report.getReporter(), Notification.TYPE_REPORT,
                "您的举报已有处理结果", "经核实，您举报的评价未违规，将继续展示。感谢反馈。", report.getId());
        return saved;
    }

    /** 据此隐藏评价 */
    public ReviewReport hideByReport(Long reportId) {
        ReviewReport report = reviewReportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("举报不存在"));
        reviewRepository.findById(report.getReviewId()).ifPresent(review -> {
            review.setStatus(Review.STATUS_HIDDEN);
            reviewRepository.save(review);
        });
        report.setStatus(ReviewReport.STATUS_HIDDEN);
        report.setHandledAt(LocalDateTime.now());
        ReviewReport saved = reviewReportRepository.save(report);
        incentiveService.notify(report.getReporter(), Notification.TYPE_REPORT,
                "您的举报已有处理结果", "经核实，您举报的评价已被隐藏处理。感谢您对社区环境的维护。", report.getId());
        return saved;
    }

    // ---------------- 回复模板 ----------------

    public List<ReplyTemplate> listTemplates() {
        return replyTemplateRepository.findAll();
    }

    public ReplyTemplate saveTemplate(ReplyTemplate template) {
        if (template.getTitle() == null || template.getTitle().trim().isEmpty()
                || template.getContent() == null || template.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("模板标题与内容不能为空");
        }
        return replyTemplateRepository.save(template);
    }

    public void deleteTemplate(Long id) {
        replyTemplateRepository.deleteById(id);
    }

    // ---------------- 敏感词库 ----------------

    public List<SensitiveWord> listWords() {
        return sensitiveWordRepository.findAll();
    }

    public SensitiveWord addWord(String word) {
        if (word == null || word.trim().isEmpty()) {
            throw new IllegalArgumentException("敏感词不能为空");
        }
        String value = word.trim();
        if (sensitiveWordRepository.existsByWord(value)) {
            throw new IllegalArgumentException("敏感词已存在");
        }
        SensitiveWord entity = new SensitiveWord();
        entity.setWord(value);
        return sensitiveWordRepository.save(entity);
    }

    public void deleteWord(Long id) {
        sensitiveWordRepository.deleteById(id);
    }
}
