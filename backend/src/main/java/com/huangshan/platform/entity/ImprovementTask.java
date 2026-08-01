package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "improvement_tasks")
@Data
public class ImprovementTask implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attraction_id", nullable = false)
    private Long attractionId;

    /** 目标平均分 */
    @Column(name = "target_avg")
    private Double targetAvg;

    /** 目标好评率（百分比，如 90 表示 90%） */
    @Column(name = "target_positive_rate")
    private Double targetPositiveRate;

    /** 截止日 */
    private LocalDate deadline;

    /** 负责人 */
    private String owner;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
