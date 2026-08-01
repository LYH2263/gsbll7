package com.huangshan.platform.service;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    public Notification push(String recipient, String type, String title, String content, Long refId) {
        if (recipient == null || recipient.isBlank()) return null;
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setRefId(refId);
        n.setRead(false);
        return notificationRepository.save(n);
    }
}
