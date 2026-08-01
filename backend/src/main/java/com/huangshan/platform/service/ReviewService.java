package com.huangshan.platform.service;

import com.huangshan.platform.dto.ReviewRequest;
import com.huangshan.platform.entity.PointsRecord;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.entity.SensitiveWord;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.SensitiveWordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ReviewService {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private SensitiveWordRepository sensitiveWordRepository;

    @Autowired
    private ReviewReportRepository reviewReportRepository;

    @Autowired
    private IncentiveService incentiveService;

    /**
     * 校验评分：必须为 1~5 的整数，禁止小数。
     * @return 校验通过后的整数评分
     */
    public int validateRating(Double rating) {
        if (rating == null) {
            throw new IllegalArgumentException("评分不能为空");
        }
        if (rating != Math.rint(rating)) {
            throw new IllegalArgumentException("评分只能是 1~5 的整数，不允许小数");
        }
        int value = rating.intValue();
        if (value < MIN_RATING || value > MAX_RATING) {
            throw new IllegalArgumentException("评分必须在 1~5 之间");
        }
        return value;
    }

    /**
     * 敏感词检测，返回命中的敏感词列表。
     * 规则：提交评价命中敏感词 → 自动进入「待审核」，不公开显示；
     *      未命中 → 直接「已通过」公开展示。
     */
    public List<String> checkSensitive(String content) {
        if (content == null || content.isEmpty()) {
            return List.of();
        }
        return sensitiveWordRepository.findAll().stream()
                .map(SensitiveWord::getWord)
                .filter(word -> word != null && !word.isEmpty() && content.contains(word))
                .collect(Collectors.toList());
    }

    public Review createReview(ReviewRequest request) {
        int rating = validateRating(request.getRating());
        if (request.getAttractionId() == null || request.getUserId() == null) {
            throw new IllegalArgumentException("景点与用户不能为空");
        }
        if (request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("评价内容不能为空");
        }

        Review review = new Review();
        review.setAttractionId(request.getAttractionId());
        review.setUserId(request.getUserId());
        review.setUsername(request.getUsername());
        review.setRating(rating);
        review.setContent(request.getContent().trim());

        // 敏感词命中 → 自动待审；未命中 → 直接通过
        List<String> hits = checkSensitive(review.getContent());
        if (!hits.isEmpty()) {
            review.setStatus(Review.STATUS_PENDING);
            review.setSensitiveHit(String.join(",", hits));
        } else {
            review.setStatus(Review.STATUS_APPROVED);
        }
        Review saved = reviewRepository.save(review);
        // 评价通过 → 发放积分（幂等）
        if (Review.STATUS_APPROVED.equals(saved.getStatus())) {
            incentiveService.grantPoints(saved.getUsername(),
                    IncentiveService.POINTS_REVIEW_APPROVED, PointsRecord.REASON_REVIEW_APPROVED, saved.getId());
        }
        return saved;
    }

    /** 用户端景点评价列表：仅展示已通过 */
    public List<Review> getAttractionReviews(Long attractionId) {
        return reviewRepository.findByAttractionIdAndStatusOrderByCreatedAtDesc(
                attractionId, Review.STATUS_APPROVED);
    }

    /** 我的评价列表：本人可见全部状态 */
    public List<Review> getUserReviews(Long userId) {
        return reviewRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    /**
     * 计算景点平均评分（仅统计已通过评价），保留 1 位小数；无评价时返回 0。
     */
    public double getAverageRating(Long attractionId) {
        List<Review> reviews = getAttractionReviews(attractionId);
        if (reviews.isEmpty()) {
            return 0;
        }
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0);
        return BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    /**
     * 删除评价，仅允许删除本人评价。
     */
    public void deleteReview(Long reviewId, Long userId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!review.getUserId().equals(userId)) {
            throw new SecurityException("只能删除本人的评价");
        }
        reviewRepository.delete(review);
    }

    /**
     * 用户举报评价。
     */
    public ReviewReport reportReview(Long reviewId, String reporter, String reason, String detail) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (reporter == null || reporter.trim().isEmpty()) {
            throw new IllegalArgumentException("请先登录后再举报");
        }
        if (review.getUsername() != null && review.getUsername().equals(reporter)) {
            throw new IllegalArgumentException("不能举报自己的评价");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("请选择举报原因");
        }
        if (reviewReportRepository.existsByReviewIdAndReporterAndStatus(
                reviewId, reporter, ReviewReport.STATUS_PENDING)) {
            throw new IllegalArgumentException("您已举报过该评价，请等待处理");
        }

        ReviewReport report = new ReviewReport();
        report.setReviewId(reviewId);
        report.setReporter(reporter.trim());
        report.setReason(reason.trim());
        report.setDetail(detail == null ? "" : detail.trim());
        report.setStatus(ReviewReport.STATUS_PENDING);
        return reviewReportRepository.save(report);
    }
}
