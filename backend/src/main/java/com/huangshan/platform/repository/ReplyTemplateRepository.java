package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ReplyTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReplyTemplateRepository extends JpaRepository<ReplyTemplate, Long> {
    List<ReplyTemplate> findAllByOrderByUpdatedAtDesc();
}
