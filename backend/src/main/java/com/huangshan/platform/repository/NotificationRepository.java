package com.huangshan.platform.repository;

import com.huangshan.platform.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientOrderByCreatedAtDesc(String recipient);

    long countByRecipientAndIsReadFalse(String recipient);

    boolean existsByRecipientAndTypeAndRelatedId(String recipient, String type, Long relatedId);
}
