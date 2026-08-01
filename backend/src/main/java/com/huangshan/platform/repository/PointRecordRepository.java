package com.huangshan.platform.repository;

import com.huangshan.platform.entity.PointRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointRecordRepository extends JpaRepository<PointRecord, Long> {
    List<PointRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
}
