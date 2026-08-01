package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "weekly_reports")
@Data
public class WeeklyReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // e.g. "2026-W30"
    private String weekLabel;

    private LocalDate weekStart;

    private LocalDate weekEnd;

    // Volume that week (all statuses)
    private Integer reviewCount;

    // Approved average that week
    private Double avgRating;

    // Change vs previous week
    private Double avgDelta;

    private Integer newReports;

    // Reviews that entered pending that week (proxy for sensitive/into-review)
    private Integer sensitiveHits;

    // Low reviews that week
    private Integer negativeTotal;

    // Closed governance that week
    private Integer negativeClosed;

    // negativeClosed / negativeTotal
    private Double closeRate;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
