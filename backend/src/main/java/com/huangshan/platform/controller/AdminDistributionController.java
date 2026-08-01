package com.huangshan.platform.controller;

import com.huangshan.platform.dto.FeaturedRequest;
import com.huangshan.platform.entity.ImprovementTask;
import com.huangshan.platform.service.IncentiveService;
import com.huangshan.platform.service.ReviewDistributionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/distribution")
@CrossOrigin(origins = "*")
public class AdminDistributionController {

    @Autowired
    private ReviewDistributionService reviewDistributionService;

    @Autowired
    private IncentiveService incentiveService;

    /** 精选候选（已通过未精选，按质量分降序） */
    @GetMapping("/featured/candidates")
    public Object featuredCandidates() {
        return reviewDistributionService.featuredCandidates();
    }

    /** 当前精选列表 */
    @GetMapping("/featured")
    public Object featuredList(@RequestParam(required = false) Long attractionId,
                               @RequestParam(required = false) String slot,
                               @RequestParam(required = false) String tag) {
        return reviewDistributionService.featuredList(attractionId, slot, tag);
    }

    /** 设为/取消精选（权重 + 展示位） */
    @PostMapping("/featured/{id}")
    public ResponseEntity<?> setFeatured(@PathVariable Long id, @RequestBody FeaturedRequest request) {
        try {
            return ResponseEntity.ok(reviewDistributionService.setFeatured(
                    id, Boolean.TRUE.equals(request.getFeatured()), request.getWeight(), request.getSlots()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ---------------- 口碑改善任务 ----------------

    @GetMapping("/tasks")
    public Object listTasks() {
        return reviewDistributionService.listTasks();
    }

    @PostMapping("/tasks")
    public ResponseEntity<?> createTask(@RequestBody ImprovementTask task) {
        try {
            return ResponseEntity.ok(reviewDistributionService.createTask(task));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<?> deleteTask(@PathVariable Long id) {
        reviewDistributionService.deleteTask(id);
        return ResponseEntity.ok(Map.of("message", "删除成功"));
    }

    // ---------------- 管理员通知中心 ----------------

    @GetMapping("/notifications")
    public Object adminNotifications() {
        return incentiveService.listFor("admin");
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Object> adminUnreadCount() {
        return Map.of("count", incentiveService.unreadCount("admin"));
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id) {
        incentiveService.markRead(id, "admin");
        return ResponseEntity.ok(Map.of("message", "已标记已读"));
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<?> markAllRead() {
        incentiveService.markAllRead("admin");
        return ResponseEntity.ok(Map.of("message", "已全部标记已读"));
    }

    /** 精选/有用/任务/通知/积分种子 */
    @PostMapping("/seed")
    public ResponseEntity<?> seed() {
        boolean seeded = reviewDistributionService.seedDistributionData();
        return ResponseEntity.ok(Map.of(
                "seeded", seeded,
                "message", seeded ? "分发演示数据已生成" : "已有精选数据，未重复生成"));
    }
}
