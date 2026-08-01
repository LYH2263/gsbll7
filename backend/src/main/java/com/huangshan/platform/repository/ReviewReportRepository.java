package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ReviewReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, Long> {
    List<ReviewReport> findByStatusOrderByCreatedAtDesc(String status);

    List<ReviewReport> findAllByOrderByCreatedAtDesc();

    boolean existsByReviewIdAndReporterAndStatus(Long reviewId, String reporter, String status);
}
