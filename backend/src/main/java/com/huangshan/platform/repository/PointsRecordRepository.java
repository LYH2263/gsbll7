package com.huangshan.platform.repository;

import com.huangshan.platform.entity.PointsRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PointsRecordRepository extends JpaRepository<PointsRecord, Long> {
    List<PointsRecord> findByUsernameOrderByCreatedAtDesc(String username);

    boolean existsByReviewIdAndReason(Long reviewId, String reason);
}
