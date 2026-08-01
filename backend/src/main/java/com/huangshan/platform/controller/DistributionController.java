package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.DistributionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/distribution")
@CrossOrigin(origins = "*")
public class DistributionController {

    @Autowired
    private DistributionService distributionService;

    @GetMapping("/featured")
    public List<Review> featured(@RequestParam(required = false) String slot,
                                 @RequestParam(required = false) String tag) {
        return distributionService.featuredList(slot, tag);
    }

    @PostMapping("/reviews/{id}/useful")
    public ResponseEntity<?> useful(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(distributionService.voteUseful(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
