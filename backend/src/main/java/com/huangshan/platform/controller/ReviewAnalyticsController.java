package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.WeeklyReport;
import com.huangshan.platform.service.ReviewAnalyticsService;
import com.huangshan.platform.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/review-analytics")
@CrossOrigin(origins = "*")
public class ReviewAnalyticsController {

    @Autowired
    private ReviewAnalyticsService analyticsService;

    @Autowired
    private ReviewService reviewService;

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> dashboard(@RequestParam(defaultValue = "7") int days) {
        return ResponseEntity.ok(analyticsService.getDashboard(days));
    }

    @GetMapping("/ranking")
    public ResponseEntity<List<Map<String, Object>>> ranking(
            @RequestParam(defaultValue = "average") String sortBy,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {
        return ResponseEntity.ok(analyticsService.getRanking(sortBy, startTime, endTime));
    }

    @GetMapping("/negative")
    public ResponseEntity<List<Review>> negativeReviews(@RequestParam(required = false) String handleStatus) {
        return ResponseEntity.ok(analyticsService.getNegativeReviews(handleStatus));
    }

    @PutMapping("/negative/{id}/assign")
    public ResponseEntity<Review> assign(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(reviewService.assignHandler(id, body.get("handler")));
    }

    @PutMapping("/negative/{id}/status")
    public ResponseEntity<Review> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(reviewService.updateHandleStatus(id, body.get("handleStatus"), body.get("handleNote")));
    }

    @GetMapping("/weekly")
    public ResponseEntity<List<WeeklyReport>> weeklyReports() {
        return ResponseEntity.ok(analyticsService.getWeeklyReports());
    }

    @PostMapping("/weekly/generate")
    public ResponseEntity<WeeklyReport> generate(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        if (weekStart != null) {
            return ResponseEntity.ok(analyticsService.generateWeeklyReport(weekStart));
        }
        return ResponseEntity.ok(analyticsService.generateCurrentWeek());
    }

    @GetMapping("/weekly/{id}/export")
    public ResponseEntity<byte[]> exportWeekly(@PathVariable Long id) {
        String md = analyticsService.exportWeeklyReportMarkdown(id);
        byte[] bytes = md.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/markdown; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=weekly-report-" + id + ".md");
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }
}
