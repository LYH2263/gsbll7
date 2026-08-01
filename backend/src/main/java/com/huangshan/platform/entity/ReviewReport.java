package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "review_reports")
@Data
public class ReviewReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "reporter_id")
    private Long reporterId;

    @Column(name = "reporter_name", length = 50)
    private String reporterName;

    @Column(length = 255)
    private String reason;

    @Column(length = 20)
    private String status;

    @Column(name = "handle_note", length = 255)
    private String handleNote;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Transient
    private String reviewContent;

    @Transient
    private String reviewUsername;

    @Transient
    private String attractionName;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null) {
            status = "PENDING";
        }
    }
}
