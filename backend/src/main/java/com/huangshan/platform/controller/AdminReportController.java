package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.service.ReviewReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/reports")
@CrossOrigin(origins = "*")
public class AdminReportController {

    @Autowired
    private ReviewReportService reviewReportService;

    @GetMapping("")
    public List<ReviewReport> list() {
        return reviewReportService.listAll();
    }

    @GetMapping("/pending")
    public List<ReviewReport> pending() {
        return reviewReportService.listPending();
    }

    @PostMapping("/{id}/handle")
    public ResponseEntity<?> handle(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            String action = body.get("action") == null ? null : String.valueOf(body.get("action"));
            return ResponseEntity.ok(reviewReportService.handle(id, action));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
