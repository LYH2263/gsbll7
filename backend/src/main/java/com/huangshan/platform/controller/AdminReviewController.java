package com.huangshan.platform.controller;

import com.huangshan.platform.dto.*;
import com.huangshan.platform.entity.ReplyTemplate;
import com.huangshan.platform.service.ReviewAdminService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminReviewController {

    @Autowired
    private ReviewAdminService reviewAdminService;

    // ---------------- 评价审核工作台 ----------------

    @GetMapping("/reviews")
    public Map<String, Object> queryReviews(
            @RequestParam(required = false) Long attractionId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reviewAdminService.queryReviews(attractionId, rating, status, tag, startTime, endTime, page, size);
    }

    /** 单条通过/隐藏 */
    @PostMapping("/reviews/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Long id, @RequestBody StatusUpdateRequest request) {
        try {
            return ResponseEntity.ok(reviewAdminService.updateStatus(id, request.getStatus()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 批量通过/隐藏 */
    @PostMapping("/reviews/batch")
    public ResponseEntity<?> batchUpdateStatus(@RequestBody StatusUpdateRequest request) {
        try {
            int count = reviewAdminService.batchUpdateStatus(request.getIds(), request.getStatus());
            return ResponseEntity.ok(Map.of("message", "已处理 " + count + " 条评价"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 官方回复（仅已通过评价） */
    @PostMapping("/reviews/{id}/reply")
    public ResponseEntity<?> reply(@PathVariable Long id, @RequestBody ReplyRequest request) {
        try {
            return ResponseEntity.ok(reviewAdminService.reply(id, request.getContent()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 评价打标签 */
    @PutMapping("/reviews/{id}/tags")
    public ResponseEntity<?> updateTags(@PathVariable Long id, @RequestBody TagsRequest request) {
        return ResponseEntity.ok(reviewAdminService.updateTags(id, request.getTags()));
    }

    /** 导出评价 CSV */
    @GetMapping("/reviews/export")
    public ResponseEntity<String> exportCsv(
            @RequestParam(required = false) Long attractionId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {
        String csv = reviewAdminService.exportCsv(attractionId, rating, status, tag, startTime, endTime);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDispositionFormData("attachment", "reviews.csv");
        return ResponseEntity.ok().headers(headers).body(csv);
    }

    // ---------------- 举报处理 ----------------

    @GetMapping("/reports")
    public Object listReports(@RequestParam(required = false) String status) {
        return reviewAdminService.listReports(status);
    }

    /** 驳回举报 */
    @PostMapping("/reports/{id}/reject")
    public ResponseEntity<?> rejectReport(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(reviewAdminService.rejectReport(id));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 据此隐藏评价 */
    @PostMapping("/reports/{id}/hide")
    public ResponseEntity<?> hideByReport(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(reviewAdminService.hideByReport(id));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ---------------- 回复模板 ----------------

    @GetMapping("/reply-templates")
    public Object listTemplates() {
        return reviewAdminService.listTemplates();
    }

    @PostMapping("/reply-templates")
    public ResponseEntity<?> saveTemplate(@RequestBody ReplyTemplate template) {
        try {
            return ResponseEntity.ok(reviewAdminService.saveTemplate(template));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/reply-templates/{id}")
    public ResponseEntity<?> deleteTemplate(@PathVariable Long id) {
        reviewAdminService.deleteTemplate(id);
        return ResponseEntity.ok(Map.of("message", "删除成功"));
    }

    // ---------------- 敏感词库 ----------------

    @GetMapping("/sensitive-words")
    public Object listWords() {
        return reviewAdminService.listWords();
    }

    @PostMapping("/sensitive-words")
    public ResponseEntity<?> addWord(@RequestBody WordRequest request) {
        try {
            return ResponseEntity.ok(reviewAdminService.addWord(request.getWord()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/sensitive-words/{id}")
    public ResponseEntity<?> deleteWord(@PathVariable Long id) {
        reviewAdminService.deleteWord(id);
        return ResponseEntity.ok(Map.of("message", "删除成功"));
    }
}
