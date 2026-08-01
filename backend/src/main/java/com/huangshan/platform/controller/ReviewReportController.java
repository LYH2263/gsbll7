package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.service.ReviewReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/review-reports")
@CrossOrigin(origins = "*")
public class ReviewReportController {

    @Autowired
    private ReviewReportService reportService;

    @PostMapping
    public ResponseEntity<ReviewReport> create(@RequestBody ReviewReport report) {
        return ResponseEntity.ok(reportService.createReport(report));
    }

    @GetMapping
    public ResponseEntity<List<ReviewReport>> list(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(reportService.getAll(status));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<ReviewReport> reject(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.get("note") : null;
        return ResponseEntity.ok(reportService.rejectReport(id, note));
    }

    @PutMapping("/{id}/resolve")
    public ResponseEntity<ReviewReport> resolve(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.get("note") : null;
        return ResponseEntity.ok(reportService.resolveAndHide(id, note));
    }
}
