package com.huangshan.platform.service;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * In-app notifications for users and admins (reply/featured/report/task events).
 */
@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    public Notification push(String recipient, String role, String type, String title, String content, Long relatedId) {
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setRole(role);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setRelatedId(relatedId);
        n.setRead(false);
        return notificationRepository.save(n);
    }

    public List<Notification> list(String recipient) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(recipient);
    }

    public List<Notification> unread(String recipient) {
        return notificationRepository.findByRecipientAndReadFalse(recipient);
    }

    public Notification markRead(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("通知不存在"));
        n.setRead(true);
        return notificationRepository.save(n);
    }

    public void markAllRead(String recipient) {
        for (Notification n : notificationRepository.findByRecipientAndReadFalse(recipient)) {
            n.setRead(true);
            notificationRepository.save(n);
        }
    }
}
