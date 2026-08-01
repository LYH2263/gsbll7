package com.huangshan.platform.service;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    public List<Notification> getUserNotifications(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Notification> getAdminNotifications() {
        return notificationRepository.findByTargetRoleOrderByCreatedAtDesc("ADMIN");
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    public long getAdminUnreadCount() {
        return notificationRepository.countByTargetRoleAndIsReadFalse("ADMIN");
    }

    @Transactional
    public Notification markRead(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("通知不存在"));
        n.setIsRead(true);
        return notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.findByUserIdOrderByCreatedAtDesc(userId).forEach(n -> n.setIsRead(true));
        notificationRepository.saveAll(notificationRepository.findByUserIdOrderByCreatedAtDesc(userId));
    }

    @Transactional
    public void markAllAdminRead() {
        List<Notification> list = notificationRepository.findByTargetRoleOrderByCreatedAtDesc("ADMIN");
        list.forEach(n -> n.setIsRead(true));
        notificationRepository.saveAll(list);
    }

    @Transactional
    public void notifyReviewReplied(Long userId, String attractionName, Long reviewId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setTitle("您的评价收到官方回复");
        n.setContent("您对「" + attractionName + "」的评价有了新的官方回复，快去看看吧。");
        n.setType("REPLY");
        n.setRelatedId(reviewId);
        notificationRepository.save(n);
    }

    @Transactional
    public void notifyReportResolved(Long userId, String result, Long reportId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setTitle("举报处理结果通知");
        n.setContent("您提交的举报已处理，处理结果：" + result);
        n.setType("REPORT");
        n.setRelatedId(reportId);
        notificationRepository.save(n);
    }
}
