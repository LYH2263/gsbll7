package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.repository.AttractionRepository;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReviewReportService {

    @Autowired
    private ReviewReportRepository reportRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AttractionRepository attractionRepository;

    @Transactional
    public ReviewReport createReport(ReviewReport report) {
        if (report.getReviewId() == null) {
            throw new IllegalArgumentException("被举报评价ID不能为空");
        }
        reviewRepository.findById(report.getReviewId())
                .orElseThrow(() -> new RuntimeException("被举报评价不存在"));
        report.setStatus("PENDING");
        return reportRepository.save(report);
    }

    public List<ReviewReport> getAll(String status) {
        List<ReviewReport> list;
        if (status != null && !status.isEmpty()) {
            list = reportRepository.findByStatusOrderByCreatedAtDesc(status);
        } else {
            list = reportRepository.findAllByOrderByCreatedAtDesc();
        }
        list.forEach(this::enrich);
        return list;
    }

    @Transactional
    public ReviewReport rejectReport(Long reportId, String note) {
        ReviewReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("举报不存在"));
        report.setStatus("REJECTED");
        report.setHandleNote(note);
        report.setHandledAt(LocalDateTime.now());
        return reportRepository.save(report);
    }

    @Transactional
    public ReviewReport resolveAndHide(Long reportId, String note) {
        ReviewReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("举报不存在"));
        Review review = reviewRepository.findById(report.getReviewId())
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setStatus("HIDDEN");
        review.setOfficialReply(null);
        review.setOfficialRepliedAt(null);
        reviewRepository.save(review);

        report.setStatus("RESOLVED");
        report.setHandleNote(note);
        report.setHandledAt(LocalDateTime.now());
        return reportRepository.save(report);
    }

    private void enrich(ReviewReport report) {
        reviewRepository.findById(report.getReviewId()).ifPresent(review -> {
            report.setReviewContent(review.getContent());
            attractionRepository.findById(review.getAttractionId())
                    .ifPresent(attr -> report.setAttractionName(attr.getName()));
            userRepository.findById(review.getUserId())
                    .ifPresent(u -> report.setReviewUsername(u.getUsername()));
        });
    }
}
