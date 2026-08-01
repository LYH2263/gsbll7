package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.AnalyticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "*")
public class AnalyticsController {

    @Autowired
    private AnalyticsService analyticsService;

    @GetMapping("/overview")
    public Map<String, Object> overview(@RequestParam(defaultValue = "7") int days) {
        return analyticsService.overview(days == 30 ? 30 : 7);
    }

    @GetMapping("/ranking")
    public List<Map<String, Object>> ranking(@RequestParam(required = false) String startDate,
                                             @RequestParam(required = false) String endDate,
                                             @RequestParam(defaultValue = "average") String sort) {
        return analyticsService.ranking(startDate, endDate, sort);
    }

    @GetMapping("/negative")
    public List<Map<String, Object>> negative(@RequestParam(required = false) String startDate,
                                              @RequestParam(required = false) String endDate,
                                              @RequestParam(required = false) String closureStatus) {
        return analyticsService.negativeReviews(startDate, endDate, closureStatus);
    }

    @PostMapping("/negative/{id}/assign")
    public Review assign(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String assignee = body.get("assignee") == null ? null : String.valueOf(body.get("assignee"));
        String closureStatus = body.get("closureStatus") == null ? null : String.valueOf(body.get("closureStatus"));
        String closureRemark = body.get("closureRemark") == null ? null : String.valueOf(body.get("closureRemark"));
        Boolean syncHide = (Boolean) body.get("syncHide");
        String hiddenReason = body.get("hiddenReason") == null ? null : String.valueOf(body.get("hiddenReason"));
        return analyticsService.assignClosure(id, assignee, closureStatus, closureRemark, syncHide, hiddenReason);
    }

    @GetMapping("/weekly")
    public List<Map<String, Object>> weeklyList() {
        return analyticsService.weeklyReports();
    }

    @GetMapping("/weekly/{weekStart}")
    public Map<String, Object> weeklyDetail(@PathVariable String weekStart) {
        return analyticsService.weeklyReport(weekStart);
    }

    @GetMapping("/weekly/{weekStart}/export")
    public ResponseEntity<byte[]> exportWeekly(@PathVariable String weekStart) {
        Map<String, Object> report = analyticsService.weeklyReport(weekStart);
        String markdown = String.valueOf(report.get("markdown"));
        byte[] bytes = markdown.getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/markdown; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=weekly-report-" + weekStart + ".md");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
