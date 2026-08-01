package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin(origins = "*")
public class NotificationController {

    @Autowired
    private NotificationRepository notificationRepository;

    @GetMapping
    public List<Notification> list(@RequestParam String recipient) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(recipient);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@RequestParam String recipient) {
        return Map.of("count", notificationRepository.countByRecipientAndReadFalse(recipient));
    }

    @PostMapping("/{id}/read")
    public Map<String, Object> markRead(@PathVariable Long id) {
        notificationRepository.findById(id).ifPresent(n -> {
            n.setRead(true);
            notificationRepository.save(n);
        });
        return Map.of("success", true);
    }

    @PostMapping("/read-all")
    public Map<String, Object> markAllRead(@RequestBody Map<String, String> body) {
        String recipient = body.get("recipient");
        List<Notification> unread = notificationRepository
                .findByRecipientOrderByCreatedAtDesc(recipient).stream()
                .filter(n -> !Boolean.TRUE.equals(n.getRead())).toList();
        unread.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(unread);
        return Map.of("success", true, "count", unread.size());
    }
}
