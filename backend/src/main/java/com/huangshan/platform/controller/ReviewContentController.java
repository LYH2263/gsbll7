package com.huangshan.platform.controller;

import com.huangshan.platform.service.ReviewContentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/review-content")
@CrossOrigin(origins = "*")
public class ReviewContentController {

    @Autowired
    private ReviewContentService contentService;

    @GetMapping("/featured")
    public List<Map<String, Object>> featured(@RequestParam(required = false) String position,
                                              @RequestParam(required = false) String tag) {
        return contentService.featuredList(position, tag);
    }

    @GetMapping("/featured/attraction/{id}")
    public List<Map<String, Object>> featuredByAttraction(@PathVariable Long id,
                                                          @RequestParam(required = false) String tag) {
        return contentService.featuredByAttraction(id, tag);
    }

    @GetMapping("/candidates")
    public List<Map<String, Object>> candidates(@RequestParam(defaultValue = "20") int limit) {
        return contentService.recalculateAndCandidates(limit);
    }

    @PostMapping("/{id}/featured")
    public Object setFeatured(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean featured = Boolean.TRUE.equals(body.get("featured"));
        Integer weight = body.get("weight") == null ? 0 : Integer.valueOf(String.valueOf(body.get("weight")));
        String position = body.get("position") == null ? "BOTH" : String.valueOf(body.get("position"));
        return contentService.setFeatured(id, featured, weight, position);
    }

    @PostMapping("/{id}/helpful")
    public Map<String, Object> helpful(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String username = body == null ? null : body.get("username");
        return contentService.toggleHelpful(id, username);
    }

    @GetMapping("/{id}/voted")
    public Map<String, Object> voted(@PathVariable Long id, @RequestParam String username) {
        return Map.of("voted", contentService.hasVoted(id, username));
    }
}
