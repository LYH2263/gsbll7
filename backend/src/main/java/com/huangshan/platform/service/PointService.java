package com.huangshan.platform.service;

import com.huangshan.platform.entity.PointRecord;
import com.huangshan.platform.repository.PointRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * User incentive points.
 *
 * RULE: 评价通过发放 +10 积分（reason="review_approved"）；被设为精选额外 +20（reason="review_featured"）。
 * 幂等：同 reviewId+reason 不重复发放。
 */
@Service
public class PointService {

    @Autowired
    private PointRecordRepository pointRecordRepository;

    public PointRecord award(String username, int points, String reason, Long reviewId) {
        // Idempotent: skip if a record with the same reviewId+reason already exists for this user
        for (PointRecord existing : pointRecordRepository.findByUsernameOrderByCreatedAtDesc(username)) {
            boolean sameReview = reviewId == null
                    ? existing.getReviewId() == null
                    : reviewId.equals(existing.getReviewId());
            if (sameReview && reason != null && reason.equals(existing.getReason())) {
                return existing;
            }
        }
        PointRecord record = new PointRecord();
        record.setUsername(username);
        record.setPoints(points);
        record.setReason(reason);
        record.setReviewId(reviewId);
        return pointRecordRepository.save(record);
    }

    public List<PointRecord> list(String username) {
        return pointRecordRepository.findByUsernameOrderByCreatedAtDesc(username);
    }

    public int totalPoints(String username) {
        int total = 0;
        for (PointRecord r : pointRecordRepository.findByUsernameOrderByCreatedAtDesc(username)) {
            if (r.getPoints() != null) {
                total += r.getPoints();
            }
        }
        return total;
    }
}
