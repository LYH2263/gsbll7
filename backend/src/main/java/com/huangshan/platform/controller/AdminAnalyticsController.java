package com.huangshan.platform.controller;

import com.huangshan.platform.dto.HandleRequest;
import com.huangshan.platform.service.ReviewAnalyticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/analytics")
@CrossOrigin(origins = "*")
public class AdminAnalyticsController {

    @Autowired
    private ReviewAnalyticsService reviewAnalyticsService;

    /** 运营总览：days = 7 / 30 */
    @GetMapping("/overview")
    public Map<String, Object> overview(@RequestParam(defaultValue = "7") int days) {
        return reviewAnalyticsService.overview(days);
    }

    /** 景点口碑排行 */
    @GetMapping("/ranking")
    public Object ranking(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "avg") String dimension,
            @RequestParam(defaultValue = "top") String order,
            @RequestParam(defaultValue = "10") int limit) {
        return reviewAnalyticsService.ranking(startTime, endTime, dimension, order, limit);
    }

    /** 差评列表（评分<=2） */
    @GetMapping("/negative")
    public Object negativeReviews(@RequestParam(required = false) String handleStatus) {
        return reviewAnalyticsService.negativeReviews(handleStatus);
    }

    /** 差评治理：分配处理人/备注/状态，可联动隐藏 */
    @PostMapping("/negative/{id}/handle")
    public ResponseEntity<?> updateHandling(@PathVariable Long id, @RequestBody HandleRequest request) {
        try {
            return ResponseEntity.ok(reviewAnalyticsService.updateHandling(id, request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 历史周报列表 */
    @GetMapping("/weekly")
    public Object weeklyReports(@RequestParam(defaultValue = "8") int weeks) {
        return reviewAnalyticsService.weeklyReports(weeks);
    }

    /** 导出周报 Markdown */
    @GetMapping("/weekly/export")
    public ResponseEntity<String> weeklyMarkdown(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        String markdown = reviewAnalyticsService.weeklyMarkdown(weekStart);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "markdown", StandardCharsets.UTF_8));
        headers.setContentDispositionFormData("attachment", "weekly-report-" + weekStart + ".md");
        return ResponseEntity.ok().headers(headers).body(markdown);
    }

    /** 演示种子数据（仅评价表为空时生成） */
    @PostMapping("/seed")
    public ResponseEntity<?> seedDemoData() {
        boolean seeded = reviewAnalyticsService.seedDemoData();
        return ResponseEntity.ok(Map.of(
                "seeded", seeded,
                "message", seeded ? "演示数据已生成" : "已有评价数据，未重复生成"));
    }
}
