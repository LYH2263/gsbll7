package com.huangshan.platform.repository;

import com.huangshan.platform.entity.PointRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PointRecordRepository extends JpaRepository<PointRecord, Long> {
    List<PointRecord> findByUsernameOrderByCreatedAtDesc(String username);
    boolean existsBySourceAndReviewId(String source, Long reviewId);
}
