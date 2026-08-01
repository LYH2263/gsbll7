package com.huangshan.platform.repository;

import com.huangshan.platform.entity.WeeklyReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WeeklyReportRepository extends JpaRepository<WeeklyReport, Long> {
    List<WeeklyReport> findAllByOrderByWeekStartDesc();
}
