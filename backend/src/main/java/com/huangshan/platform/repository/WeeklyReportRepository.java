package com.huangshan.platform.repository;

import com.huangshan.platform.entity.WeeklyReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface WeeklyReportRepository extends JpaRepository<WeeklyReport, Long> {

    List<WeeklyReport> findAllByOrderByWeekStartDesc();

    Optional<WeeklyReport> findByWeekStart(LocalDate weekStart);
}
