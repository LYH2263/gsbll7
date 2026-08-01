package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.WeeklyReport;
import com.huangshan.platform.repository.WeeklyReportRepository;
import com.huangshan.platform.service.AnalyticsService;
import com.huangshan.platform.service.SeedService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/analytics")
@CrossOrigin(origins = "*")
public class AnalyticsController {

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private SeedService seedService;

    @Autowired
    private WeeklyReportRepository weeklyReportRepository;

    @GetMapping("/overview")
    public Map<String, Object> overview(@RequestParam(defaultValue = "7") int days) {
        return analyticsService.overview(days);
    }

    @GetMapping("/ranking")
    public Map<String, Object> ranking(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        Map<String, Object> result = new HashMap<>();
        result.put("ranking", analyticsService.ranking(start, end));
        return result;
    }

    @GetMapping("/negative")
    public List<Review> negative(@RequestParam(required = false) String handleStatus) {
        return analyticsService.negativeList(handleStatus);
    }

    @PostMapping("/negative/{id}/handle")
    public ResponseEntity<?> handle(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            String handler = body.get("handler") == null ? null : String.valueOf(body.get("handler"));
            String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
            String status = body.get("status") == null ? null : String.valueOf(body.get("status"));
            return ResponseEntity.ok(analyticsService.handleNegative(id, handler, note, status));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/weekly")
    public List<WeeklyReport> weekly() {
        return weeklyReportRepository.findAllByOrderByWeekStartDesc();
    }

    @PostMapping("/weekly/generate")
    public List<WeeklyReport> generateWeekly() {
        return analyticsService.generateWeeklyReports();
    }

    @GetMapping("/weekly/{id}/export")
    public ResponseEntity<byte[]> exportWeekly(@PathVariable Long id) {
        WeeklyReport wr = weeklyReportRepository.findById(id).orElse(null);
        if (wr == null) {
            return ResponseEntity.notFound().build();
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("weekLabel,weekStart,weekEnd,reviewCount,avgRating,avgDelta,newReports,sensitiveHits,negativeTotal,negativeClosed,closeRate,summary,createdAt\n");
        sb.append(csv(wr.getWeekLabel())).append(',');
        sb.append(csv(wr.getWeekStart() == null ? "" : wr.getWeekStart().toString())).append(',');
        sb.append(csv(wr.getWeekEnd() == null ? "" : wr.getWeekEnd().toString())).append(',');
        sb.append(csv(wr.getReviewCount() == null ? "" : String.valueOf(wr.getReviewCount()))).append(',');
        sb.append(csv(wr.getAvgRating() == null ? "" : String.valueOf(wr.getAvgRating()))).append(',');
        sb.append(csv(wr.getAvgDelta() == null ? "" : String.valueOf(wr.getAvgDelta()))).append(',');
        sb.append(csv(wr.getNewReports() == null ? "" : String.valueOf(wr.getNewReports()))).append(',');
        sb.append(csv(wr.getSensitiveHits() == null ? "" : String.valueOf(wr.getSensitiveHits()))).append(',');
        sb.append(csv(wr.getNegativeTotal() == null ? "" : String.valueOf(wr.getNegativeTotal()))).append(',');
        sb.append(csv(wr.getNegativeClosed() == null ? "" : String.valueOf(wr.getNegativeClosed()))).append(',');
        sb.append(csv(wr.getCloseRate() == null ? "" : String.valueOf(wr.getCloseRate()))).append(',');
        sb.append(csv(wr.getSummary())).append(',');
        sb.append(csv(wr.getCreatedAt() == null ? "" : wr.getCreatedAt().format(fmt))).append('\n');
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=weekly_" + wr.getWeekLabel() + ".csv");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @PostMapping("/seed")
    public Map<String, Object> seed() {
        return seedService.seedDemoData();
    }

    private String csv(String value) {
        if (value == null) {
            value = "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
