package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.ReviewReportService;
import com.huangshan.platform.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@CrossOrigin(origins = "*")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ReviewReportService reviewReportService;

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Review review) {
        try {
            return ResponseEntity.ok(reviewService.create(review));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/attraction/{attractionId}")
    public Map<String, Object> getByAttraction(@PathVariable Long attractionId) {
        List<Review> reviews = reviewService.getApprovedByAttraction(attractionId);
        Map<String, Object> result = new HashMap<>();
        result.put("reviews", reviews);
        result.put("average", reviewService.calculateAverage(reviews));
        result.put("count", reviews.size());
        return result;
    }

    @GetMapping("/user/{userId}")
    public List<Review> getByUser(@PathVariable Long userId) {
        return reviewService.getByUser(userId);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, @RequestParam Long userId) {
        try {
            reviewService.deleteOwnReview(id, userId);
            return ResponseEntity.ok(Map.of("message", "删除成功"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/report")
    public ResponseEntity<?> report(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String reporterId = body.get("reporterId") == null ? null : String.valueOf(body.get("reporterId"));
        String reason = body.get("reason") == null ? null : String.valueOf(body.get("reason"));
        reviewReportService.create(id, reporterId, reason);
        return ResponseEntity.ok(Map.of("message", "举报成功"));
    }
}
