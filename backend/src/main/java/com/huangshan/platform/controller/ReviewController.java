package com.huangshan.platform.controller;

import com.huangshan.platform.dto.ReportRequest;
import com.huangshan.platform.dto.ReviewRequest;
import com.huangshan.platform.entity.Review;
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

    @PostMapping
    public ResponseEntity<?> createReview(@RequestBody ReviewRequest request) {
        try {
            return ResponseEntity.ok(reviewService.createReview(request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 景点评价列表 + 平均分 */
    @GetMapping("/attraction/{attractionId}")
    public Map<String, Object> getAttractionReviews(@PathVariable Long attractionId) {
        List<Review> reviews = reviewService.getAttractionReviews(attractionId);
        Map<String, Object> result = new HashMap<>();
        result.put("average", reviewService.getAverageRating(attractionId));
        result.put("count", reviews.size());
        result.put("reviews", reviews);
        return result;
    }

    /** 我的评价列表 */
    @GetMapping("/user/{userId}")
    public List<Review> getUserReviews(@PathVariable Long userId) {
        return reviewService.getUserReviews(userId);
    }

    /** 删除本人评价 */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteReview(@PathVariable Long id, @RequestParam Long userId) {
        try {
            reviewService.deleteReview(id, userId);
            return ResponseEntity.ok(Map.of("message", "删除成功"));
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(Map.of("message", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** 用户举报评价 */
    @PostMapping("/{id}/reports")
    public ResponseEntity<?> reportReview(@PathVariable Long id, @RequestBody ReportRequest request) {
        try {
            return ResponseEntity.ok(reviewService.reportReview(
                    id, request.getReporter(), request.getReason(), request.getDetail()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
