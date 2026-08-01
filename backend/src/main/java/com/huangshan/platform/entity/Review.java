package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
@Data
public class Review implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 状态：待审核 */
    public static final String STATUS_PENDING = "PENDING";
    /** 状态：已通过 */
    public static final String STATUS_APPROVED = "APPROVED";
    /** 状态：已隐藏 */
    public static final String STATUS_HIDDEN = "HIDDEN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attraction_id", nullable = false)
    private Long attractionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String username;

    /** 评分：仅允许 1~5 的整数 */
    @Column(nullable = false)
    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String content;

    /** 审核状态：PENDING / APPROVED / HIDDEN */
    @Column(nullable = false)
    private String status = STATUS_APPROVED;

    /** 运营标签，多个以英文逗号分隔（如：风景,交通） */
    private String tags;

    /** 官方回复内容 */
    @Column(name = "official_reply", columnDefinition = "TEXT")
    private String officialReply;

    @Column(name = "reply_time")
    private LocalDateTime replyTime;

    /** 命中的敏感词，多个以英文逗号分隔（提交时自动进入待审的依据） */
    @Column(name = "sensitive_hit")
    private String sensitiveHit;

    /** 差评治理：处理人 */
    private String handler;

    /** 差评治理：处理备注 */
    @Column(name = "handle_note", columnDefinition = "TEXT")
    private String handleNote;

    /** 差评治理状态：TODO 待处理 / DOING 处理中 / DONE 已闭环，null 表示未处理 */
    @Column(name = "handle_status")
    private String handleStatus;

    @Column(name = "handle_time")
    private LocalDateTime handleTime;

    /** 是否精选评价（仅已通过评价可设为精选） */
    @Column(nullable = false)
    private Boolean featured = false;

    /** 精选排序权重，越大越靠前 */
    @Column(name = "featured_weight")
    private Integer featuredWeight = 0;

    /** 精选展示位，多个以英文逗号分隔：detail 景点详情精华区 / home 首页口碑轮播 */
    @Column(name = "featured_slots")
    private String featuredSlots;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
