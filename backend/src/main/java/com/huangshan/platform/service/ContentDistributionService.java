package com.huangshan.platform.service;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.entity.PointRecord;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.repository.NotificationRepository;
import com.huangshan.platform.repository.PointRecordRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ContentDistributionService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PointRecordRepository pointRecordRepository;

    /**
     * 质量分计算规则（独立模块，不放在页面组件）：
     * - 评分权重：评分 * 10（10~50 分）
     * - 正文长度：每 50 字 +5 分，上限 20 分
     * - 标签：每个标签 +5 分，上限 15 分
     * - 有用数：每个有用 +2 分，上限 15 分
     * 满分 100，用于精选候选排序
     */
    public double calculateQualityScore(Review review) {
        double score = 0;
        score += Math.min(review.getRating() * 10, 50);
        int len = review.getContent() != null ? review.getContent().length() : 0;
        score += Math.min((len / 50) * 5, 20);
        int tagCount = 0;
        if (review.getTags() != null && !review.getTags().isEmpty()) {
            tagCount = review.getTags().split(",").length;
        }
        score += Math.min(tagCount * 5, 15);
        int helpful = review.getHelpfulCount() != null ? review.getHelpfulCount() : 0;
        score += Math.min(helpful * 2, 15);
        return Math.round(score * 10.0) / 10.0;
    }

    @Transactional
    public Review setFeatured(Long reviewId, boolean featured, Integer weight, String position) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!"APPROVED".equals(review.getStatus())) {
            throw new IllegalStateException("仅已通过评价可设为精选");
        }
        review.setFeatured(featured);
        review.setFeaturedWeight(weight != null ? weight : 100);
        review.setFeaturedPosition(position);
        Review saved = reviewRepository.save(review);

        if (featured) {
            Notification n = new Notification();
            n.setUserId(review.getUserId());
            n.setTitle("您的评价被设为精选");
            n.setContent("您对「" + review.getAttractionName() + "」的评价已被官方选为精选评价，感谢您的分享！");
            n.setType("FEATURED");
            n.setRelatedId(reviewId);
            notificationRepository.save(n);
        }
        return saved;
    }

    @Transactional
    public Review incrementHelpful(Long reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        int current = review.getHelpfulCount() != null ? review.getHelpfulCount() : 0;
        review.setHelpfulCount(current + 1);
        return reviewRepository.save(review);
    }

    public List<Review> getFeaturedReviews(String position, String tag) {
        return reviewRepository.findAll().stream()
                .filter(r -> Boolean.TRUE.equals(r.getFeatured()))
                .filter(r -> "APPROVED".equals(r.getStatus()))
                .filter(r -> position == null || position.isEmpty() || position.equals(r.getFeaturedPosition()))
                .filter(r -> tag == null || tag.isEmpty() || (r.getTags() != null && r.getTags().contains(tag)))
                .sorted((a, b) -> {
                    int wa = a.getFeaturedWeight() != null ? a.getFeaturedWeight() : 0;
                    int wb = b.getFeaturedWeight() != null ? b.getFeaturedWeight() : 0;
                    if (wa != wb) return wb - wa;
                    return Double.compare(calculateQualityScore(b), calculateQualityScore(a));
                })
                .collect(java.util.stream.Collectors.toList());
    }

    @Transactional
    public void awardPoints(Long userId, Long reviewId, int points, String reason) {
        PointRecord record = new PointRecord();
        record.setUserId(userId);
        record.setReviewId(reviewId);
        record.setPoints(points);
        record.setReason(reason);
        record.setType("REVIEW_APPROVED");
        pointRecordRepository.save(record);

        Notification n = new Notification();
        n.setUserId(userId);
        n.setTitle("积分到账");
        n.setContent("恭喜！您的评价已通过审核，获得 " + points + " 积分。");
        n.setType("POINTS");
        n.setRelatedId(reviewId);
        notificationRepository.save(n);
    }

    public List<PointRecord> getPointRecords(Long userId) {
        return pointRecordRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public int getTotalPoints(Long userId) {
        return pointRecordRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .mapToInt(PointRecord::getPoints).sum();
    }
}
