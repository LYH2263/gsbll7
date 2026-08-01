package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "points_records")
@Data
public class PointsRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 原因：评价通过 +10 */
    public static final String REASON_REVIEW_APPROVED = "REVIEW_APPROVED";
    /** 原因：评价被设为精选 +20 */
    public static final String REASON_FEATURED_BONUS = "FEATURED_BONUS";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private Integer points;

    /** 积分原因：REVIEW_APPROVED / FEATURED_BONUS */
    @Column(nullable = false)
    private String reason;

    /** 关联评价 id */
    @Column(name = "review_id")
    private Long reviewId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
