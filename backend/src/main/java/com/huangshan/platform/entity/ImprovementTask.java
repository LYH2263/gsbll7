package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "improvement_tasks")
@Data
public class ImprovementTask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long attractionId;

    private String attractionName;

    private Double targetAvg;

    private Double targetGoodRate;

    private String owner;

    private LocalDate deadline;

    // "open" | "doing" | "done"
    private String status;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (status == null) {
            status = "open";
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
