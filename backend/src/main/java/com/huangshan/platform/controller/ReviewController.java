package com.huangshan.platform.controller;

import com.huangshan.platform.dto.ReviewRequest;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.service.ReviewReportService;
import com.huangshan.platform.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@CrossOrigin(origins = "*")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;
    @Autowired
    private ReviewReportService reportService;

    @PostMapping
    public Map<String, Object> submit(@RequestBody ReviewRequest request) {
        ReviewService.SubmitResult result = reviewService.submitReview(request);
        Map<String, Object> resp = new java.util.HashMap<>();
        resp.put("success", result.isSuccess());
        resp.put("message", result.getMessage() == null ? "" : result.getMessage());
        resp.put("status", result.getStatus() == null ? "" : result.getStatus());
        return resp;
    }

    @GetMapping("/attraction/{attractionId}")
    public Map<String, Object> byAttraction(@PathVariable Long attractionId) {
        return reviewService.getAttractionReviewData(attractionId);
    }

    @GetMapping("/user/{username}")
    public List<Map<String, Object>> byUser(@PathVariable String username) {
        return reviewService.getUserReviews(username);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> deleteOwn(@PathVariable Long id,
                                         @RequestParam String username) {
        reviewService.deleteUserReview(id, username);
        return Map.of("success", true);
    }

    @PostMapping("/{id}/report")
    public ReviewReport report(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String reporter = body == null ? null : body.get("reporter");
        String reason = body == null ? null : body.get("reason");
        return reportService.createReport(id, reporter, reason);
    }

    @GetMapping("/admin/list")
    public Object adminList(@RequestParam(required = false) Long attractionId,
                            @RequestParam(required = false) Integer rating,
                            @RequestParam(required = false) String status,
                            @RequestParam(required = false) String tag,
                            @RequestParam(required = false) String keyword,
                            @RequestParam(required = false) String startTime,
                            @RequestParam(required = false) String endTime,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "10") int size) {
        return reviewService.searchReviews(attractionId, rating, status, tag, keyword,
                startTime, endTime, page, size);
    }

    @PostMapping("/admin/{id}/approve")
    public Object approve(@PathVariable Long id) {
        return reviewService.updateStatus(id, "APPROVED", null);
    }

    @PostMapping("/admin/{id}/hide")
    public Object hide(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String reason = body == null ? null : body.get("reason");
        return reviewService.updateStatus(id, "HIDDEN", reason);
    }

    @PostMapping("/admin/batch-approve")
    public Map<String, Object> batchApprove(@RequestBody Map<String, List<Long>> body) {
        int count = reviewService.batchUpdateStatus(body.get("ids"), "APPROVED", null);
        return Map.of("success", true, "count", count);
    }

    @PostMapping("/admin/batch-hide")
    public Map<String, Object> batchHide(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("ids");
        String reason = body.get("reason") == null ? null : String.valueOf(body.get("reason"));
        int count = reviewService.batchUpdateStatus(ids, "HIDDEN", reason);
        return Map.of("success", true, "count", count);
    }

    @PostMapping("/admin/{id}/reply")
    public Object reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return reviewService.reply(id, body.get("admin"), body.get("content"));
    }

    @DeleteMapping("/admin/{id}/reply")
    public Map<String, Object> deleteReply(@PathVariable Long id) {
        reviewService.deleteReply(id);
        return Map.of("success", true);
    }

    @GetMapping("/admin/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long attractionId,
                                         @RequestParam(required = false) Integer rating,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String tag,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String startTime,
                                         @RequestParam(required = false) String endTime) {
        String csv = reviewService.exportReviewsCsv(attractionId, rating, status, tag,
                keyword, startTime, endTime);
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] csvBytes = csv.getBytes(StandardCharsets.UTF_8);
        byte[] data = new byte[bom.length + csvBytes.length];
        System.arraycopy(bom, 0, data, 0, bom.length);
        System.arraycopy(csvBytes, 0, data, bom.length, csvBytes.length);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=reviews.csv");
        return ResponseEntity.ok().headers(headers).body(data);
    }
}
