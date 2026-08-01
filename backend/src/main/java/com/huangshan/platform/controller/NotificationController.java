package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin(origins = "*")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @GetMapping
    public List<Notification> list(@RequestParam String recipient) {
        return notificationService.list(recipient);
    }

    @GetMapping("/unread")
    public List<Notification> unread(@RequestParam String recipient) {
        return notificationService.unread(recipient);
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(notificationService.markRead(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/read-all")
    public Map<String, Object> markAllRead(@RequestParam String recipient) {
        notificationService.markAllRead(recipient);
        return Map.of("message", "已全部标记为已读");
    }
}
