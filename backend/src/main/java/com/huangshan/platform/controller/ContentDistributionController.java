package com.huangshan.platform.controller;

import com.huangshan.platform.entity.PointRecord;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.ContentDistributionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/content")
@CrossOrigin(origins = "*")
public class ContentDistributionController {

    @Autowired
    private ContentDistributionService service;

    @GetMapping("/featured")
    public ResponseEntity<List<Review>> getFeatured(
            @RequestParam(required = false) String position,
            @RequestParam(required = false) String tag) {
        return ResponseEntity.ok(service.getFeaturedReviews(position, tag));
    }

    @PutMapping("/reviews/{id}/featured")
    public ResponseEntity<Review> setFeatured(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        boolean featured = body.get("featured") != null && (Boolean) body.get("featured");
        Integer weight = body.get("weight") != null ? ((Number) body.get("weight")).intValue() : 100;
        String position = body.get("position") != null ? (String) body.get("position") : "DETAIL";
        return ResponseEntity.ok(service.setFeatured(id, featured, weight, position));
    }

    @PostMapping("/reviews/{id}/helpful")
    public ResponseEntity<Review> helpful(@PathVariable Long id) {
        return ResponseEntity.ok(service.incrementHelpful(id));
    }

    @GetMapping("/quality-score/{id}")
    public ResponseEntity<Map<String, Object>> qualityScore(
            @PathVariable Long id,
            @Autowired com.huangshan.platform.repository.ReviewRepository reviewRepository) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        double score = service.calculateQualityScore(review);
        return ResponseEntity.ok(Map.of("reviewId", id, "qualityScore", score));
    }

    @GetMapping("/points/{userId}")
    public ResponseEntity<List<PointRecord>> getPoints(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getPointRecords(userId));
    }

    @GetMapping("/points/{userId}/total")
    public ResponseEntity<Map<String, Object>> getTotalPoints(@PathVariable Long userId) {
        return ResponseEntity.ok(Map.of("userId", userId, "total", service.getTotalPoints(userId)));
    }

    @PostMapping("/points/award")
    public ResponseEntity<Void> awardPoints(@RequestBody Map<String, Object> body) {
        Long userId = ((Number) body.get("userId")).longValue();
        Long reviewId = body.get("reviewId") != null ? ((Number) body.get("reviewId")).longValue() : null;
        int points = ((Number) body.get("points")).intValue();
        String reason = (String) body.getOrDefault("reason", "评价奖励");
        service.awardPoints(userId, reviewId, points, reason);
        return ResponseEntity.ok().build();
    }
}
