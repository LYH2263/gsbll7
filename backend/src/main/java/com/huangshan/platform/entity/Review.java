package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
@Data
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attraction_id", nullable = false)
    private Long attractionId;

    @Column(name = "attraction_name")
    private String attractionName;

    @Column(name = "attraction_image", length = 500)
    private String attractionImage;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private String username;

    @Column(name = "user_avatar", length = 500)
    private String userAvatar;

    @Column(name = "order_no", length = 64)
    private String orderNo;

    @Column(nullable = false)
    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(length = 255)
    private String tags;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "hidden_reason", length = 255)
    private String hiddenReason;

    @Column(name = "sensitive_hit")
    private Boolean sensitiveHit;

    @Column(name = "matched_words", length = 255)
    private String matchedWords;

    @Column(name = "closure_status", length = 20)
    private String closureStatus;

    @Column(name = "assignee", length = 64)
    private String assignee;

    @Column(name = "closure_remark", length = 500)
    private String closureRemark;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "is_featured")
    private Boolean featured;

    @Column(name = "feature_weight", columnDefinition = "INT DEFAULT 0")
    private Integer featureWeight;

    @Column(name = "feature_position", length = 50)
    private String featurePosition;

    @Column(name = "featured_at")
    private LocalDateTime featuredAt;

    @Column(name = "helpful_count", columnDefinition = "INT DEFAULT 0")
    private Integer helpfulCount;

    @Column(name = "quality_score", columnDefinition = "DOUBLE DEFAULT 0")
    private Double qualityScore;

    @Column(name = "points_awarded")
    private Boolean pointsAwarded;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        if (status == null) {
            status = "PENDING";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
