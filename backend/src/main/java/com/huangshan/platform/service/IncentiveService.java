package com.huangshan.platform.service;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.entity.PointsRecord;
import com.huangshan.platform.repository.NotificationRepository;
import com.huangshan.platform.repository.PointsRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 激励基础服务：积分发放与站内通知原语。
 *
 * 积分规则（落库可查，points_records 表）：
 *   评价「通过」（提交直过或审核通过）→ +10（REVIEW_APPROVED）
 *   评价被设为「精选」→ +20（FEATURED_BONUS）
 *   同一评价同一原因仅发放一次（按 reviewId + reason 幂等）。
 */
@Service
public class IncentiveService {

    public static final int POINTS_REVIEW_APPROVED = 10;
    public static final int POINTS_FEATURED_BONUS = 20;

    @Autowired
    private PointsRecordRepository pointsRecordRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    /** 发放积分（幂等：同一评价同一原因仅发放一次），返回是否实际发放 */
    public boolean grantPoints(String username, int points, String reason, Long reviewId) {
        if (username == null || username.isEmpty() || reviewId == null) {
            return false;
        }
        if (pointsRecordRepository.existsByReviewIdAndReason(reviewId, reason)) {
            return false;
        }
        PointsRecord record = new PointsRecord();
        record.setUsername(username);
        record.setPoints(points);
        record.setReason(reason);
        record.setReviewId(reviewId);
        pointsRecordRepository.save(record);
        return true;
    }

    public List<PointsRecord> pointsLedger(String username) {
        return pointsRecordRepository.findByUsernameOrderByCreatedAtDesc(username);
    }

    public int pointsTotal(String username) {
        return pointsRecordRepository.findByUsernameOrderByCreatedAtDesc(username).stream()
                .mapToInt(PointsRecord::getPoints).sum();
    }

    /** 写入站内通知；relatedId 非空时按 recipient+type+relatedId 去重 */
    public Notification notify(String recipient, String type, String title, String content, Long relatedId) {
        if (relatedId != null
                && notificationRepository.existsByRecipientAndTypeAndRelatedId(recipient, type, relatedId)) {
            return null;
        }
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setRelatedId(relatedId);
        return notificationRepository.save(notification);
    }

    public List<Notification> listFor(String recipient) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(recipient);
    }

    public long unreadCount(String recipient) {
        return notificationRepository.countByRecipientAndIsReadFalse(recipient);
    }

    public void markRead(Long id, String recipient) {
        notificationRepository.findById(id).ifPresent(n -> {
            if (recipient.equals(n.getRecipient())) {
                n.setIsRead(true);
                notificationRepository.save(n);
            }
        });
    }

    public void markAllRead(String recipient) {
        List<Notification> list = notificationRepository.findByRecipientOrderByCreatedAtDesc(recipient);
        list.forEach(n -> n.setIsRead(true));
        notificationRepository.saveAll(list);
    }
}
