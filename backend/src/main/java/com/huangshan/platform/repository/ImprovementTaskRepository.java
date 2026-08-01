package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ImprovementTask;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ImprovementTaskRepository extends JpaRepository<ImprovementTask, Long> {
    List<ImprovementTask> findAllByOrderByCreatedAtDesc();
}
