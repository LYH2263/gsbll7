package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Handles review reports: users report a review, admins reject the report or hide the
 * underlying review.
 */
@Service
public class ReviewReportService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewReportRepository reviewReportRepository;

    public ReviewReport create(Long reviewId, String reporterId, String reason) {
        ReviewReport report = new ReviewReport();
        report.setReviewId(reviewId);
        report.setReporterId(reporterId);
        report.setReason(reason);
        return reviewReportRepository.save(report);
    }

    public List<ReviewReport> listAll() {
        return reviewReportRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<ReviewReport> listPending() {
        return reviewReportRepository.findByStatusOrderByCreatedAtDesc("pending");
    }

    public ReviewReport handle(Long id, String action) {
        ReviewReport report = reviewReportRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("举报不存在"));
        if ("reject".equals(action)) {
            report.setStatus("rejected");
        } else if ("hide".equals(action)) {
            report.setStatus("hidden");
            reviewRepository.findById(report.getReviewId()).ifPresent(review -> {
                review.setStatus("hidden");
                reviewRepository.save(review);
            });
        } else {
            throw new IllegalArgumentException("无效的操作");
        }
        report.setHandleTime(LocalDateTime.now());
        return reviewReportRepository.save(report);
    }
}
