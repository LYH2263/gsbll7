package com.huangshan.platform.controller;

import com.huangshan.platform.service.IncentiveService;
import com.huangshan.platform.service.ReviewDistributionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/distribution")
@CrossOrigin(origins = "*")
public class DistributionController {

    @Autowired
    private ReviewDistributionService reviewDistributionService;

    @Autowired
    private IncentiveService incentiveService;

    /** 用户端精选流：仅精选且已通过，支持展示位/景点/标签筛选 */
    @GetMapping("/featured")
    public Object featuredList(@RequestParam(required = false) Long attractionId,
                               @RequestParam(required = false) String slot,
                               @RequestParam(required = false) String tag) {
        return reviewDistributionService.featuredList(attractionId, slot, tag);
    }

    /** 点/取消「有用」 */
    @PostMapping("/useful/{reviewId}")
    public ResponseEntity<?> toggleUseful(@PathVariable Long reviewId, @RequestParam String username) {
        try {
            return ResponseEntity.ok(reviewDistributionService.toggleUseful(reviewId, username));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ---------------- 用户通知 ----------------

    @GetMapping("/notifications")
    public Object userNotifications(@RequestParam String username) {
        return incentiveService.listFor(username);
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Object> userUnreadCount(@RequestParam String username) {
        return Map.of("count", incentiveService.unreadCount(username));
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id, @RequestParam String username) {
        incentiveService.markRead(id, username);
        return ResponseEntity.ok(Map.of("message", "已标记已读"));
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<?> markAllRead(@RequestParam String username) {
        incentiveService.markAllRead(username);
        return ResponseEntity.ok(Map.of("message", "已全部标记已读"));
    }

    // ---------------- 用户积分 ----------------

    @GetMapping("/points")
    public Map<String, Object> userPoints(@RequestParam String username) {
        return Map.of(
                "total", incentiveService.pointsTotal(username),
                "ledger", incentiveService.pointsLedger(username));
    }
}
