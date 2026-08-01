package com.huangshan.platform.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "comments")
@Data
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "用户ID不能为空")
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @NotNull(message = "景点ID不能为空")
    @Column(name = "attraction_id", nullable = false)
    private Long attractionId;

    @Size(max = 2000, message = "评价内容不能超过2000个字符")
    @Column(columnDefinition = "TEXT")
    private String content;

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分最低为1分")
    @Max(value = 5, message = "评分最高为5分")
    @Column(nullable = false)
    private Integer rating;

    @Column(length = 20)
    private String status;

    @Column(name = "tags", length = 255)
    private String tags;

    @Column(name = "official_reply", columnDefinition = "TEXT")
    private String officialReply;

    @Column(name = "official_replied_at")
    private LocalDateTime officialRepliedAt;

    @Column(name = "order_id", length = 64)
    private String orderId;

    @Column(name = "sensitive_hit")
    private Boolean sensitiveHit;

    @Column(name = "handle_status", length = 20)
    private String handleStatus;

    @Column(name = "handler", length = 50)
    private String handler;

    @Column(name = "handle_note", length = 500)
    private String handleNote;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "featured")
    private Boolean featured;

    @Column(name = "featured_weight")
    private Integer featuredWeight;

    @Column(name = "featured_position")
    private String featuredPosition;

    @Column(name = "helpful_count")
    private Integer helpfulCount;

    @Column(name = "points_awarded")
    private Integer pointsAwarded;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private String username;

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
