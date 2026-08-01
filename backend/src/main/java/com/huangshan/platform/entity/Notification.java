package com.huangshan.platform.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Data
public class Notification implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 类型：官方回复 */
    public static final String TYPE_REPLY = "REPLY";
    /** 类型：设为精选 */
    public static final String TYPE_FEATURED = "FEATURED";
    /** 类型：举报处理结果 */
    public static final String TYPE_REPORT = "REPORT";
    /** 类型：改善任务到期提醒 */
    public static final String TYPE_TASK = "TASK";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 接收人：用户名为用户通知；"admin" 为管理员通知 */
    @Column(nullable = false)
    private String recipient;

    /** 通知类型：REPLY / FEATURED / REPORT / TASK */
    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    /** 关联业务 id（用于任务提醒等场景的去重） */
    @Column(name = "related_id")
    private Long relatedId;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
