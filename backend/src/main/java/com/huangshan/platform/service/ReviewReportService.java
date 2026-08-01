package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class ReviewReportService {

    @Autowired
    private ReviewReportRepository reportRepository;
    @Autowired
    private ReviewRepository reviewRepository;

    public ReviewReport createReport(Long reviewId, String reporter, String reason) {
        if (reviewId == null) throw new RuntimeException("评价ID不能为空");
        ReviewReport report = new ReviewReport();
        report.setReviewId(reviewId);
        report.setReporter(reporter);
        report.setReason(reason);
        report.setStatus("PENDING");
        return reportRepository.save(report);
    }

    public List<Map<String, Object>> listReports(String status) {
        List<ReviewReport> reports = (status == null || status.isBlank())
                ? reportRepository.findAllByOrderByCreatedAtDesc()
                : reportRepository.findByStatusOrderByCreatedAtDesc(status);

        List<Long> reviewIds = reports.stream().map(ReviewReport::getReviewId).distinct().toList();
        Map<Long, Review> reviewMap = new HashMap<>();
        if (!reviewIds.isEmpty()) {
            for (Review r : reviewRepository.findAllById(reviewIds)) {
                reviewMap.put(r.getId(), r);
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (ReviewReport r : reports) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.getId());
            item.put("reviewId", r.getReviewId());
            item.put("reporter", r.getReporter());
            item.put("reason", r.getReason());
            item.put("status", r.getStatus());
            item.put("handledBy", r.getHandledBy());
            item.put("handleRemark", r.getHandleRemark());
            item.put("createdAt", r.getCreatedAt());
            item.put("handledAt", r.getHandledAt());
            Review review = reviewMap.get(r.getReviewId());
            if (review != null) {
                item.put("reviewContent", review.getContent());
                item.put("reviewUsername", review.getUsername());
                item.put("reviewRating", review.getRating());
                item.put("attractionName", review.getAttractionName());
                item.put("reviewStatus", review.getStatus());
            }
            result.add(item);
        }
        return result;
    }

    @Transactional
    public ReviewReport handleReport(Long id, String action, String admin, String remark) {
        ReviewReport report = reportRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("举报记录不存在"));
        report.setHandledBy(admin == null ? "管理员" : admin);
        report.setHandleRemark(remark);
        report.setHandledAt(LocalDateTime.now());

        if ("HIDE".equalsIgnoreCase(action)) {
            report.setStatus("HIDDEN");
            reviewRepository.findById(report.getReviewId()).ifPresent(review -> {
                review.setStatus("HIDDEN");
                review.setHiddenReason("因举报被隐藏：" + (remark == null ? "" : remark));
                reviewRepository.save(review);
            });
        } else {
            report.setStatus("REJECTED");
        }
        return reportRepository.save(report);
    }
}
