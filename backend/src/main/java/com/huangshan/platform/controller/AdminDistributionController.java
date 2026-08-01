package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ImprovementTask;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.DistributionService;
import com.huangshan.platform.service.TaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/distribution")
@CrossOrigin(origins = "*")
public class AdminDistributionController {

    @Autowired
    private DistributionService distributionService;

    @Autowired
    private TaskService taskService;

    @GetMapping("/candidates")
    public List<Review> candidates() {
        return distributionService.featuredCandidates();
    }

    @PostMapping("/reviews/{id}/feature")
    public ResponseEntity<?> feature(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            boolean featured = body.get("featured") != null && Boolean.parseBoolean(String.valueOf(body.get("featured")));
            Integer weight = body.get("weight") == null ? null : Integer.valueOf(String.valueOf(body.get("weight")));
            String slot = body.get("slot") == null ? null : String.valueOf(body.get("slot"));
            return ResponseEntity.ok(distributionService.setFeatured(id, featured, weight, slot));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/tasks")
    public List<ImprovementTask> tasks() {
        return taskService.list();
    }

    @PostMapping("/tasks")
    public ResponseEntity<?> createTask(@RequestBody Map<String, Object> body) {
        try {
            ImprovementTask t = new ImprovementTask();
            t.setAttractionId(body.get("attractionId") == null ? null : Long.valueOf(String.valueOf(body.get("attractionId"))));
            t.setAttractionName(body.get("attractionName") == null ? null : String.valueOf(body.get("attractionName")));
            t.setTargetAvg(body.get("targetAvg") == null ? null : Double.valueOf(String.valueOf(body.get("targetAvg"))));
            t.setTargetGoodRate(body.get("targetGoodRate") == null ? null : Double.valueOf(String.valueOf(body.get("targetGoodRate"))));
            t.setOwner(body.get("owner") == null ? null : String.valueOf(body.get("owner")));
            t.setDeadline(body.get("deadline") == null ? null : LocalDate.parse(String.valueOf(body.get("deadline"))));
            t.setNote(body.get("note") == null ? null : String.valueOf(body.get("note")));
            return ResponseEntity.ok(taskService.create(t));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<?> updateTask(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            String status = body.get("status") == null ? null : String.valueOf(body.get("status"));
            String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
            return ResponseEntity.ok(taskService.updateStatus(id, status, note));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/tasks/{id}/progress")
    public ResponseEntity<?> progress(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(taskService.progress(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/tasks/check-due")
    public Map<String, Object> checkDue() {
        int pushed = taskService.checkDueSoon();
        return Map.of("message", "已推送 " + pushed + " 条即将到期任务提醒");
    }
}
