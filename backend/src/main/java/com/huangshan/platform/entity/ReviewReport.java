package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "review_reports")
@Data
public class ReviewReport implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 待处理 */
    public static final String STATUS_PENDING = "PENDING";
    /** 已驳回 */
    public static final String STATUS_REJECTED = "REJECTED";
    /** 已据此隐藏评价 */
    public static final String STATUS_HIDDEN = "HIDDEN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(nullable = false)
    private String reporter;

    @Column(nullable = false)
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String detail;

    /** 处理状态：PENDING / REJECTED / HIDDEN */
    @Column(nullable = false)
    private String status = STATUS_PENDING;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
