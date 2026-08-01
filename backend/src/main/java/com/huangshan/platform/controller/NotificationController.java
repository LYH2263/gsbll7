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
    private NotificationService service;

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Notification>> userNotifications(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getUserNotifications(userId));
    }

    @GetMapping("/admin")
    public ResponseEntity<List<Notification>> adminNotifications() {
        return ResponseEntity.ok(service.getAdminNotifications());
    }

    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<Map<String, Long>> userUnread(@PathVariable Long userId) {
        return ResponseEntity.ok(Map.of("count", service.getUnreadCount(userId)));
    }

    @GetMapping("/admin/unread")
    public ResponseEntity<Map<String, Long>> adminUnread() {
        return ResponseEntity.ok(Map.of("count", service.getAdminUnreadCount()));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<Notification> markRead(@PathVariable Long id) {
        return ResponseEntity.ok(service.markRead(id));
    }

    @PutMapping("/user/{userId}/read-all")
    public ResponseEntity<Void> markAllUserRead(@PathVariable Long userId) {
        service.markAllRead(userId);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/admin/read-all")
    public ResponseEntity<Void> markAllAdminRead() {
        service.markAllAdminRead();
        return ResponseEntity.ok().build();
    }
}
