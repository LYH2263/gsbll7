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

    @Column(name = "user_id")
    private Long userId;

    // Denormalized display name so the list can be shown without a join in this demo
    private String username;

    @Column(name = "attraction_id")
    private Long attractionId;

    @Column(name = "attraction_name")
    private String attractionName;

    // Rating must be an integer between 1 and 5 (validated in ReviewService)
    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String content;

    // Moderation status: "pending" | "approved" | "hidden"
    private String status;

    @Column(columnDefinition = "TEXT")
    private String officialReply;

    private LocalDateTime replyTime;

    // Comma-joined tags e.g. "风景,交通"
    private String tags;

    // Related order id
    private String orderId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // Negative-governance fields (low-rating handling). null handleStatus = not in governance.
    // handleStatus: "pending" | "processing" | "closed"
    private String handler;

    @Column(columnDefinition = "TEXT")
    private String handleNote;

    private String handleStatus;

    private LocalDateTime handleTime;

    // Word-of-mouth distribution & incentive fields (not defaulted in @PrePersist)
    // Set as featured (curated)
    private Boolean featured;

    // Sort weight, higher first
    private Integer featuredWeight;

    // "detail" (景点详情精华区) | "home" (首页口碑轮播) | "both" | null
    private String featuredSlot;

    // "有用" votes
    private Integer usefulCount;

    // Computed quality score (formula lives solely in QualityScoreService)
    private Double qualityScore;

    @PrePersist
    protected void onCreate() {
        if (status == null) {
            status = "approved";
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
