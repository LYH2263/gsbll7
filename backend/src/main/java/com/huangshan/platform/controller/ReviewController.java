package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@CrossOrigin(origins = "*")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    @PostMapping
    public ResponseEntity<Review> createReview(@Valid @RequestBody Review review) {
        return ResponseEntity.ok(reviewService.createReview(review));
    }

    @GetMapping("/attraction/{attractionId}")
    public ResponseEntity<List<Review>> getApprovedReviews(@PathVariable Long attractionId) {
        return ResponseEntity.ok(reviewService.getApprovedReviewsByAttraction(attractionId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Review>> getReviewsByUser(@PathVariable Long userId) {
        return ResponseEntity.ok(reviewService.getReviewsByUser(userId));
    }

    @GetMapping("/attraction/{attractionId}/stats")
    public ResponseEntity<Map<String, Object>> getStats(@PathVariable Long attractionId) {
        return ResponseEntity.ok(reviewService.getAttractionReviewStats(attractionId));
    }

    @GetMapping("/admin/query")
    public ResponseEntity<Map<String, Object>> queryReviews(
            @RequestParam(required = false) Long attractionId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(reviewService.queryReviews(attractionId, rating, status, tag,
                startTime, endTime, page, size));
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<Review> approve(@PathVariable Long id) {
        return ResponseEntity.ok(reviewService.approveReview(id));
    }

    @PutMapping("/{id}/hide")
    public ResponseEntity<Review> hide(@PathVariable Long id) {
        return ResponseEntity.ok(reviewService.hideReview(id));
    }

    @PutMapping("/batch/approve")
    public ResponseEntity<List<Review>> batchApprove(@RequestBody Map<String, List<Long>> body) {
        return ResponseEntity.ok(reviewService.batchApprove(body.get("ids")));
    }

    @PutMapping("/batch/hide")
    public ResponseEntity<List<Review>> batchHide(@RequestBody Map<String, List<Long>> body) {
        return ResponseEntity.ok(reviewService.batchHide(body.get("ids")));
    }

    @PutMapping("/{id}/reply")
    public ResponseEntity<Review> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(reviewService.replyReview(id, body.get("reply")));
    }

    @PutMapping("/{id}/tags")
    public ResponseEntity<Review> updateTags(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(reviewService.updateTags(id, body.get("tags")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReview(@PathVariable Long id, @RequestParam Long userId) {
        reviewService.deleteReview(id, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/admin/{id}")
    public ResponseEntity<Void> adminDelete(@PathVariable Long id) {
        reviewService.adminDeleteReview(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) Long attractionId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {
        String csv = reviewService.exportCsv(attractionId, rating, status, tag, startTime, endTime);
        byte[] bytes = csv.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=reviews.csv");
        return new ResponseEntity<>(bytes, headers, org.springframework.http.HttpStatus.OK);
    }
}
