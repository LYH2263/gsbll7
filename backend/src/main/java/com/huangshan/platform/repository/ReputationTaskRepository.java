package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ReputationTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReputationTaskRepository extends JpaRepository<ReputationTask, Long> {
    List<ReputationTask> findAllByOrderByCreatedAtDesc();
    List<ReputationTask> findByAttractionIdOrderByCreatedAtDesc(Long attractionId);
}
