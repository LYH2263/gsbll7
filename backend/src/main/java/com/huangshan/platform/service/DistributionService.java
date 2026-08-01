package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Word-of-mouth distribution: curating featured reviews, "有用" votes and public listing.
 * Public/featured content is APPROVED only. The quality-score formula lives solely in
 * QualityScoreService.
 */
@Service
public class DistributionService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private QualityScoreService qualityScoreService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private PointService pointService;

    /**
     * Mark/unmark a review as featured. Only approved reviews can be featured.
     * Recomputes the quality score. When turning featured on, notifies the author and awards points.
     */
    public Review setFeatured(Long id, boolean featured, Integer weight, String slot) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        if (!"approved".equals(review.getStatus())) {
            throw new IllegalArgumentException("只能精选已通过的评价");
        }
        review.setFeatured(featured);
        review.setFeaturedWeight(weight);
        review.setFeaturedSlot(slot);
        review.setQualityScore(qualityScoreService.calculate(review));
        Review saved = reviewRepository.save(review);

        if (featured) {
            notificationService.push(saved.getUsername(), "user", "featured",
                    "您的评价被设为精选",
                    "恭喜，您对「" + saved.getAttractionName() + "」的评价已被设为精选，将在口碑展示区展示。",
                    saved.getId());
            pointService.award(saved.getUsername(), 20, "review_featured", saved.getId());
        }
        return saved;
    }

    /**
     * Increment "有用" votes on a review and recompute the quality score.
     */
    public Review voteUseful(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("评价不存在"));
        int current = review.getUsefulCount() == null ? 0 : review.getUsefulCount();
        review.setUsefulCount(current + 1);
        review.setQualityScore(qualityScoreService.calculate(review));
        return reviewRepository.save(review);
    }

    /**
     * Public featured list: approved && featured. Slot match if slot given (a "both" query matches any;
     * a review with slot "both" shows in any slot). Optional tag filter. Sorted by featuredWeight desc
     * (null=0) then qualityScore desc.
     */
    public List<Review> featuredList(String slot, String tag) {
        List<Review> all = reviewRepository.findAll();
        List<Review> result = new ArrayList<>();
        for (Review r : all) {
            if (!"approved".equals(r.getStatus())) {
                continue;
            }
            if (!Boolean.TRUE.equals(r.getFeatured())) {
                continue;
            }
            if (slot != null && !slot.isEmpty() && !"both".equals(slot)) {
                String rs = r.getFeaturedSlot();
                if (!(slot.equals(rs) || "both".equals(rs))) {
                    continue;
                }
            }
            if (tag != null && !tag.isEmpty() && (r.getTags() == null || !r.getTags().contains(tag))) {
                continue;
            }
            result.add(r);
        }
        result.sort((a, b) -> {
            int wa = a.getFeaturedWeight() == null ? 0 : a.getFeaturedWeight();
            int wb = b.getFeaturedWeight() == null ? 0 : b.getFeaturedWeight();
            if (wa != wb) {
                return Integer.compare(wb, wa);
            }
            double qa = a.getQualityScore() == null ? 0.0 : a.getQualityScore();
            double qb = b.getQualityScore() == null ? 0.0 : b.getQualityScore();
            return Double.compare(qb, qa);
        });
        return result;
    }

    /**
     * Admin helper: approved reviews sorted by (on-the-fly) quality score desc, top 20.
     */
    public List<Review> featuredCandidates() {
        List<Review> all = reviewRepository.findAll();
        List<Review> approved = new ArrayList<>();
        for (Review r : all) {
            if ("approved".equals(r.getStatus())) {
                approved.add(r);
            }
        }
        approved.sort((a, b) -> Double.compare(
                qualityScoreService.calculate(b), qualityScoreService.calculate(a)));
        if (approved.size() > 20) {
            return new ArrayList<>(approved.subList(0, 20));
        }
        return approved;
    }

    /**
     * Award the +10 approval reward (reason "review_approved") for an approved review. Idempotent
     * via PointService.
     */
    public void awardApprovalPoints(Review r) {
        if (r == null || r.getUsername() == null) {
            return;
        }
        pointService.award(r.getUsername(), 10, "review_approved", r.getId());
    }
}
