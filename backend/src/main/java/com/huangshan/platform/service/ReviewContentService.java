package com.huangshan.platform.service;

import com.huangshan.platform.entity.*;
import com.huangshan.platform.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class ReviewContentService {

    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private HelpfulVoteRepository helpfulVoteRepository;
    @Autowired
    private PointRecordRepository pointRecordRepository;
    @Autowired
    private ReviewReplyRepository replyRepository;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private ReviewQualityCalculator qualityCalculator;

    /** 精选展示位：首页口碑轮播 / 景点详情精华区。 */
    public static final String POSITION_HOME = "HOME";
    public static final String POSITION_DETAIL = "DETAIL";
    public static final String POSITION_BOTH = "BOTH";

    /** 积分规则：评价通过后发放 20 积分，被设为精选额外奖励 30 积分。 */
    private static final int POINTS_APPROVED = 20;
    private static final int POINTS_FEATURED = 30;

    @Transactional
    public Map<String, Object> toggleHelpful(Long reviewId, String username) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (username == null || username.isBlank()) {
            throw new RuntimeException("请先登录");
        }
        if (username.equals(review.getUsername())) {
            throw new RuntimeException("不能为自己的评价点有用");
        }
        Optional<HelpfulVote> existing = helpfulVoteRepository.findByReviewIdAndUsername(reviewId, username);
        boolean voted;
        if (existing.isPresent()) {
            helpfulVoteRepository.delete(existing.get());
            review.setHelpfulCount(Math.max(0, (review.getHelpfulCount() == null ? 0 : review.getHelpfulCount()) - 1));
            voted = false;
        } else {
            HelpfulVote vote = new HelpfulVote();
            vote.setReviewId(reviewId);
            vote.setUsername(username);
            helpfulVoteRepository.save(vote);
            review.setHelpfulCount((review.getHelpfulCount() == null ? 0 : review.getHelpfulCount()) + 1);
            voted = true;
        }
        review.setQualityScore(qualityCalculator.calculate(review));
        reviewRepository.save(review);

        Map<String, Object> res = new HashMap<>();
        res.put("voted", voted);
        res.put("helpfulCount", review.getHelpfulCount());
        res.put("qualityScore", review.getQualityScore());
        return res;
    }

    public boolean hasVoted(Long reviewId, String username) {
        if (username == null || username.isBlank()) return false;
        return helpfulVoteRepository.existsByReviewIdAndUsername(reviewId, username);
    }

    /**
     * 重算全部评价质量分并返回候选列表（按质量分倒序），供管理端精选参考。
     */
    public List<Map<String, Object>> recalculateAndCandidates(int limit) {
        List<Review> all = reviewRepository.findAll();
        for (Review r : all) {
            if (r.getHelpfulCount() == null) r.setHelpfulCount(0);
            r.setQualityScore(qualityCalculator.calculate(r));
        }
        reviewRepository.saveAll(all);
        return all.stream()
                .filter(r -> "APPROVED".equals(r.getStatus()))
                .sorted(Comparator.comparingDouble(Review::getQualityScore).reversed())
                .limit(limit <= 0 ? 20 : limit)
                .map(this::toMap)
                .toList();
    }

    @Transactional
    public Review setFeatured(Long id, boolean featured, Integer weight, String position) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!"APPROVED".equals(review.getStatus())) {
            throw new RuntimeException("仅已通过评价可设为精选");
        }
        review.setFeatured(featured);
        if (featured) {
            review.setFeatureWeight(weight == null ? 0 : weight);
            review.setFeaturePosition(position == null ? POSITION_BOTH : position);
            review.setFeaturedAt(LocalDateTime.now());
            awardPoints(review, "FEATURED", POINTS_FEATURED, "评价入选精选奖励");
            notificationService.push(review.getUsername(), "FEATURED",
                    "您的评价被设为精选",
                    "您对「" + review.getAttractionName() + "」的评价已入选精选，奖励 " + POINTS_FEATURED + " 积分！",
                    review.getId());
        } else {
            review.setFeatureWeight(0);
            review.setFeaturePosition(null);
            review.setFeaturedAt(null);
        }
        review.setQualityScore(qualityCalculator.calculate(review));
        return reviewRepository.save(review);
    }

    public List<Map<String, Object>> featuredList(String position, String tag) {
        List<Review> list = reviewRepository
                .findByStatusAndFeaturedTrueOrderByFeatureWeightDescCreatedAtDesc("APPROVED");
        return list.stream()
                .filter(r -> position == null || position.isBlank()
                        || POSITION_BOTH.equals(r.getFeaturePosition())
                        || position.equals(r.getFeaturePosition()))
                .filter(r -> tag == null || tag.isBlank()
                        || (r.getTags() != null && r.getTags().contains(tag)))
                .map(this::toMap)
                .toList();
    }

    public List<Map<String, Object>> featuredByAttraction(Long attractionId, String tag) {
        return reviewRepository
                .findByAttractionIdAndStatusAndFeaturedTrueOrderByFeatureWeightDescCreatedAtDesc(attractionId, "APPROVED")
                .stream()
                .filter(r -> tag == null || tag.isBlank()
                        || (r.getTags() != null && r.getTags().contains(tag)))
                .map(this::toMap)
                .toList();
    }

    /** 评价通过时发放积分（仅一次），由审核通过流程调用。 */
    @Transactional
    public void onApproved(Review review) {
        if (review == null) return;
        awardPoints(review, "APPROVED", POINTS_APPROVED, "评价通过奖励");
    }

    private void awardPoints(Review review, String source, int points, String remark) {
        if (Boolean.TRUE.equals(review.getPointsAwarded()) && "APPROVED".equals(source)) return;
        if (pointRecordRepository.existsBySourceAndReviewId(source, review.getId())) return;
        PointRecord record = new PointRecord();
        record.setUsername(review.getUsername());
        record.setPoints(points);
        record.setSource(source);
        record.setReviewId(review.getId());
        record.setRemark(remark);
        pointRecordRepository.save(record);
        if ("APPROVED".equals(source)) {
            review.setPointsAwarded(true);
            reviewRepository.save(review);
        }
    }

    private Map<String, Object> toMap(Review r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("attractionId", r.getAttractionId());
        m.put("attractionName", r.getAttractionName());
        m.put("attractionImage", r.getAttractionImage());
        m.put("username", r.getUsername());
        m.put("userAvatar", r.getUserAvatar());
        m.put("rating", r.getRating());
        m.put("content", r.getContent());
        m.put("tags", r.getTags() == null ? List.of() : Arrays.stream(r.getTags().split(",")).map(String::trim).toList());
        m.put("featured", Boolean.TRUE.equals(r.getFeatured()));
        m.put("featureWeight", r.getFeatureWeight() == null ? 0 : r.getFeatureWeight());
        m.put("featurePosition", r.getFeaturePosition());
        m.put("helpfulCount", r.getHelpfulCount() == null ? 0 : r.getHelpfulCount());
        m.put("qualityScore", r.getQualityScore() == null ? 0 : r.getQualityScore());
        m.put("createdAt", r.getCreatedAt());
        replyRepository.findByReviewId(r.getId()).ifPresent(reply -> {
            Map<String, Object> replyMap = new LinkedHashMap<>();
            replyMap.put("id", reply.getId());
            replyMap.put("admin", reply.getAdmin());
            replyMap.put("content", reply.getContent());
            replyMap.put("createdAt", reply.getCreatedAt());
            m.put("reply", replyMap);
        });
        if (!m.containsKey("reply")) m.put("reply", null);
        return m;
    }
}
