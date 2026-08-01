package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.SensitiveWord;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.SensitiveWordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Centralizes all review business rules: rating validation (integer 1~5, no decimals),
 * average-score calculation, sensitive-word moderation and admin filtering.
 * Controllers/pages only call these methods; they never re-implement the rules themselves.
 */
@Service
public class ReviewService {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private SensitiveWordRepository sensitiveWordRepository;

    /**
     * Validates that a rating is a non-null integer within the 1~5 range.
     * Decimals are impossible here because the field is an int, but we still guard the range.
     */
    public void validateRating(Integer rating) {
        if (rating == null) {
            throw new IllegalArgumentException("评分不能为空");
        }
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new IllegalArgumentException("评分必须是 " + MIN_RATING + "~" + MAX_RATING + " 的整数");
        }
    }

    /**
     * Computes the average rating for a list of reviews, rounded to one decimal place.
     * Returns 0 when there are no reviews.
     */
    public double calculateAverage(List<Review> reviews) {
        if (reviews == null || reviews.isEmpty()) {
            return 0.0;
        }
        double sum = 0;
        for (Review r : reviews) {
            if (r.getRating() != null) {
                sum += r.getRating();
            }
        }
        double avg = sum / reviews.size();
        return Math.round(avg * 10.0) / 10.0;
    }

    /**
     * Returns true when the content contains any stored sensitive word.
     */
    public boolean containsSensitiveWord(String content) {
        if (content == null || content.isEmpty()) {
            return false;
        }
        for (SensitiveWord w : sensitiveWordRepository.findAll()) {
            if (w.getWord() != null && !w.getWord().isEmpty() && content.contains(w.getWord())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Creates a review. Hitting a sensitive word routes the review to pending review;
     * otherwise it is auto-approved and visible.
     */
    public Review create(Review review) {
        validateRating(review.getRating());
        if (containsSensitiveWord(review.getContent())) {
            review.setStatus("pending");
        } else {
            review.setStatus("approved");
        }
        return reviewRepository.save(review);
    }

    public List<Review> getByAttraction(Long attractionId) {
        return reviewRepository.findByAttractionIdOrderByCreatedAtDesc(attractionId);
    }

    public List<Review> getApprovedByAttraction(Long attractionId) {
        return reviewRepository.findByAttractionIdAndStatusOrderByCreatedAtDesc(attractionId, "approved");
    }

    public List<Review> getByUser(Long userId) {
        return reviewRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public double getAttractionAverage(Long attractionId) {
        return calculateAverage(getApprovedByAttraction(attractionId));
    }

    /**
     * Deletes a review, but only when it belongs to the requesting user.
     * Throws when the review does not exist or the owner does not match.
     */
    public void deleteOwnReview(Long reviewId, Long userId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        if (userId == null || !userId.equals(review.getUserId())) {
            throw new IllegalArgumentException("只能删除本人的评价");
        }
        reviewRepository.deleteById(reviewId);
    }

    public Review approve(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        review.setStatus("approved");
        return reviewRepository.save(review);
    }

    public Review hide(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        review.setStatus("hidden");
        return reviewRepository.save(review);
    }

    public void batchUpdateStatus(List<Long> ids, String status) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (Long id : ids) {
            reviewRepository.findById(id).ifPresent(review -> {
                review.setStatus(status);
                reviewRepository.save(review);
            });
        }
    }

    /**
     * Adds an official reply. Only meaningful after approval, but not blocked here.
     */
    public Review reply(Long id, String content) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        review.setOfficialReply(content);
        review.setReplyTime(java.time.LocalDateTime.now());
        return reviewRepository.save(review);
    }

    /**
     * Admin filtering: loads all reviews and filters in-memory by non-null criteria.
     * Ordered by createdAt desc.
     */
    public List<Review> filter(Long attractionId, Integer rating, String status, String tag,
                               LocalDate start, LocalDate end) {
        List<Review> all = reviewRepository.findAll();
        List<Review> result = new ArrayList<>();
        for (Review r : all) {
            if (attractionId != null && !attractionId.equals(r.getAttractionId())) {
                continue;
            }
            if (rating != null && !rating.equals(r.getRating())) {
                continue;
            }
            if (status != null && !status.isEmpty() && !status.equals(r.getStatus())) {
                continue;
            }
            if (tag != null && !tag.isEmpty() && (r.getTags() == null || !r.getTags().contains(tag))) {
                continue;
            }
            if ((start != null || end != null)) {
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
}
