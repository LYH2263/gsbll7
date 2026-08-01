package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.repository.AttractionRepository;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AttractionRepository attractionRepository;

    @Autowired
    private SensitiveWordService sensitiveWordService;

    @Autowired
    private ContentDistributionService contentDistributionService;

    @Autowired
    private NotificationService notificationService;

    public Integer validateRating(Integer rating) {
        if (rating == null) {
            throw new IllegalArgumentException("评分不能为空");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("评分必须在1到5之间");
        }
        return rating;
    }

    @Transactional
    public Review createReview(Review review) {
        validateRating(review.getRating());
        if (review.getUserId() == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        if (review.getAttractionId() == null) {
            throw new IllegalArgumentException("景点ID不能为空");
        }
        userRepository.findById(review.getUserId())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        attractionRepository.findById(review.getAttractionId())
                .orElseThrow(() -> new RuntimeException("景点不存在"));

        if (review.getTags() == null) {
            review.setTags("");
        }
        if (review.getStatus() == null) {
            boolean hit = sensitiveWordService.containsSensitiveWord(review.getContent());
            review.setSensitiveHit(hit);
            review.setStatus(hit ? "PENDING" : "APPROVED");
        }
        if (review.getRating() != null && review.getRating() <= 2) {
            review.setHandleStatus("PENDING");
        }
        if (review.getFeatured() == null) review.setFeatured(false);
        if (review.getFeaturedWeight() == null) review.setFeaturedWeight(100);
        if (review.getHelpfulCount() == null) review.setHelpfulCount(0);
        if (review.getPointsAwarded() == null) review.setPointsAwarded(0);
        Review saved = reviewRepository.save(review);
        if ("APPROVED".equals(saved.getStatus()) && saved.getPointsAwarded() == 0) {
            awardPointsForReview(saved);
        }
        return saved;
    }

    private void awardPointsForReview(Review review) {
        int points = 20 + review.getRating() * 5;
        if (review.getTags() != null && !review.getTags().isEmpty()) points += 10;
        contentDistributionService.awardPoints(review.getUserId(), review.getId(), points, "评价通过奖励");
        review.setPointsAwarded(points);
        reviewRepository.save(review);
    }

    public List<Review> getApprovedReviewsByAttraction(Long attractionId) {
        List<Review> reviews = reviewRepository
                .findByAttractionIdAndStatusOrderByCreatedAtDesc(attractionId, "APPROVED");
        enrich(reviews);
        return reviews;
    }

    public List<Review> getAllReviewsByAttraction(Long attractionId) {
        List<Review> reviews = reviewRepository.findByAttractionIdAndStatusOrderByCreatedAtDesc(attractionId, "APPROVED");
        enrich(reviews);
        return reviews;
    }

    public List<Review> getReviewsByUser(Long userId) {
        List<Review> reviews = reviewRepository.findByUserIdOrderByCreatedAtDesc(userId);
        enrich(reviews);
        return reviews;
    }

    public Map<String, Object> getAttractionReviewStats(Long attractionId) {
        List<Review> reviews = reviewRepository
                .findByAttractionIdAndStatusOrderByCreatedAtDesc(attractionId, "APPROVED");
        Map<String, Object> stats = new HashMap<>();
        long count = reviews.size();
        stats.put("count", count);
        if (count == 0) {
            stats.put("averageRating", 0.0);
            stats.put("distribution", new int[]{0, 0, 0, 0, 0});
        } else {
            double sum = reviews.stream().mapToInt(Review::getRating).sum();
            double average = Math.round(sum / count * 10.0) / 10.0;
            stats.put("averageRating", average);
            int[] distribution = new int[5];
            for (Review review : reviews) {
                distribution[review.getRating() - 1]++;
            }
            stats.put("distribution", distribution);
        }
        return stats;
    }

    public Map<String, Object> queryReviews(Long attractionId, Integer rating, String status,
                                            String tag, LocalDateTime startTime, LocalDateTime endTime,
                                            int page, int size) {
        Specification<Review> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (attractionId != null) {
                predicates.add(cb.equal(root.get("attractionId"), attractionId));
            }
            if (rating != null) {
                predicates.add(cb.equal(root.get("rating"), rating));
            }
            if (status != null && !status.isEmpty()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (tag != null && !tag.isEmpty()) {
                predicates.add(cb.like(root.get("tags"), "%" + tag + "%"));
            }
            if (startTime != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startTime));
            }
            if (endTime != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endTime));
            }
            query.orderBy(cb.desc(root.get("createdAt")));
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        var pageable = org.springframework.data.domain.PageRequest.of(Math.max(page - 1, 0), size);
        var result = reviewRepository.findAll(spec, pageable);
        enrich(result.getContent());

        Map<String, Object> resp = new HashMap<>();
        resp.put("list", result.getContent());
        resp.put("total", result.getTotalElements());
        resp.put("page", page);
        resp.put("size", size);
        return resp;
    }

    @Transactional
    public Review approveReview(Long reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setStatus("APPROVED");
        Review saved = reviewRepository.save(review);
        if (saved.getPointsAwarded() == null || saved.getPointsAwarded() == 0) {
            awardPointsForReview(saved);
        }
        return saved;
    }

    @Transactional
    public Review hideReview(Long reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setStatus("HIDDEN");
        review.setOfficialReply(null);
        review.setOfficialRepliedAt(null);
        return reviewRepository.save(review);
    }

    @Transactional
    public List<Review> batchApprove(List<Long> ids) {
        List<Review> reviews = reviewRepository.findAllById(ids);
        reviews.forEach(r -> r.setStatus("APPROVED"));
        return reviewRepository.saveAll(reviews);
    }

    @Transactional
    public List<Review> batchHide(List<Long> ids) {
        List<Review> reviews = reviewRepository.findAllById(ids);
        reviews.forEach(r -> {
            r.setStatus("HIDDEN");
            r.setOfficialReply(null);
            r.setOfficialRepliedAt(null);
        });
        return reviewRepository.saveAll(reviews);
    }

    @Transactional
    public Review replyReview(Long reviewId, String reply) {
        if (reply == null || reply.trim().isEmpty()) {
            throw new IllegalArgumentException("回复内容不能为空");
        }
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!"APPROVED".equals(review.getStatus())) {
            throw new IllegalStateException("仅已通过的评价可官方回复");
        }
        review.setOfficialReply(reply.trim());
        review.setOfficialRepliedAt(LocalDateTime.now());
        Review saved = reviewRepository.save(review);
        notificationService.notifyReviewReplied(review.getUserId(), review.getAttractionName(), review.getId());
        return saved;
    }

    @Transactional
    public Review updateTags(Long reviewId, String tags) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setTags(tags);
        return reviewRepository.save(review);
    }

    @Transactional
    public void deleteReview(Long reviewId, Long userId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!review.getUserId().equals(userId)) {
            throw new RuntimeException("无权删除他人评价");
        }
        reviewRepository.delete(review);
    }

    @Transactional
    public void adminDeleteReview(Long reviewId) {
        reviewRepository.deleteById(reviewId);
    }

    @Transactional
    public Review assignHandler(Long reviewId, String handler) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setHandler(handler);
        if (review.getHandleStatus() == null || "PENDING".equals(review.getHandleStatus())) {
            review.setHandleStatus("PROCESSING");
        }
        return reviewRepository.save(review);
    }

    @Transactional
    public Review updateHandleStatus(Long reviewId, String handleStatus, String handleNote) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setHandleStatus(handleStatus);
        if (handleNote != null) {
            review.setHandleNote(handleNote);
        }
        if ("CLOSED".equals(handleStatus)) {
            review.setHandledAt(LocalDateTime.now());
        }
        return reviewRepository.save(review);
    }

    public String exportCsv(Long attractionId, Integer rating, String status,
                            String tag, LocalDateTime startTime, LocalDateTime endTime) {
        Map<String, Object> result = queryReviews(attractionId, rating, status, tag,
                startTime, endTime, 1, 100000);
        @SuppressWarnings("unchecked")
        List<Review> list = (List<Review>) result.get("list");

        StringBuilder sb = new StringBuilder();
        sb.append("ID,用户,景点,评分,状态,标签,评价内容,官方回复,关联订单,创建时间\n");
        for (Review r : list) {
            sb.append(r.getId()).append(",")
              .append(csvEscape(r.getUsername())).append(",")
              .append(csvEscape(r.getAttractionName())).append(",")
              .append(r.getRating()).append(",")
              .append(csvEscape(r.getStatus())).append(",")
              .append(csvEscape(r.getTags())).append(",")
              .append(csvEscape(r.getContent())).append(",")
              .append(csvEscape(r.getOfficialReply())).append(",")
              .append(csvEscape(r.getOrderId())).append(",")
              .append(r.getCreatedAt() != null ? r.getCreatedAt().toString() : "").append("\n");
        }
        return sb.toString();
    }

    private String csvEscape(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    private void enrich(List<Review> reviews) {
        reviews.forEach(review -> {
            userRepository.findById(review.getUserId())
                    .ifPresent(user -> review.setUsername(user.getUsername()));
            attractionRepository.findById(review.getAttractionId())
                    .ifPresent(attraction -> review.setAttractionName(attraction.getName()));
        });
    }
}
