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

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(name = "week_end", nullable = false)
    private LocalDate weekEnd;

    @Column(name = "week_label", length = 20)
    private String weekLabel;

    @Column(name = "review_count")
    private Integer reviewCount;

    @Column(name = "avg_rating")
    private Double avgRating;

    @Column(name = "prev_avg_rating")
    private Double prevAvgRating;

    @Column(name = "new_reports")
    private Integer newReports;

    @Column(name = "sensitive_hits")
    private Integer sensitiveHits;

    @Column(name = "negative_count")
    private Integer negativeCount;

    @Column(name = "negative_closed")
    private Integer negativeClosed;

    @Column(name = "close_rate")
    private Double closeRate;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
