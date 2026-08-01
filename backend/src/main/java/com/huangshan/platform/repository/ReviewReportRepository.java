package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ReviewReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewReportRepository extends JpaRepository<ReviewReport, Long> {

    List<ReviewReport> findByStatusOrderByCreatedAtDesc(String status);

    List<ReviewReport> findAllByOrderByCreatedAtDesc();

    long countByStatus(String status);
}
