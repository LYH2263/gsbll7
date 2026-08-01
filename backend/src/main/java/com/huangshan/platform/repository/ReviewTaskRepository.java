package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ReviewTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewTaskRepository extends JpaRepository<ReviewTask, Long> {
    List<ReviewTask> findAllByOrderByCreatedAtDesc();
    List<ReviewTask> findByAttractionIdOrderByCreatedAtDesc(Long attractionId);
    List<ReviewTask> findByStatusOrderByDueDateAsc(String status);
}
