package com.huangshan.platform.controller;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/reviews")
@CrossOrigin(origins = "*")
public class AdminReviewController {

    @Autowired
    private ReviewService reviewService;

    @GetMapping("")
    public Map<String, Object> list(
            @RequestParam(required = false) Long attractionId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        List<Review> all = reviewService.filter(attractionId, rating, status, tag, start, end);
        int total = all.size();
        int from = Math.max(0, page * size);
        int to = Math.min(total, from + size);
        List<Review> content = from >= total ? new ArrayList<>() : all.subList(from, to);

        Map<String, Object> result = new HashMap<>();
        result.put("content", content);
        result.put("total", total);
        result.put("page", page);
        result.put("size", size);
        return result;
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(reviewService.approve(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/hide")
    public ResponseEntity<?> hide(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(reviewService.hide(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/batch")
    public ResponseEntity<?> batch(@RequestBody Map<String, Object> body) {
        Object idsObj = body.get("ids");
        String action = body.get("action") == null ? null : String.valueOf(body.get("action"));
        List<Long> ids = new ArrayList<>();
        if (idsObj instanceof List<?>) {
            for (Object o : (List<?>) idsObj) {
                if (o != null) {
                    ids.add(Long.valueOf(String.valueOf(o).trim()));
                }
            }
        }
        String status;
        if ("approve".equals(action)) {
            status = "approved";
        } else if ("hide".equals(action)) {
            status = "hidden";
        } else {
            return ResponseEntity.badRequest().body(Map.of("message", "无效的操作"));
        }
        reviewService.batchUpdateStatus(ids, status);
        return ResponseEntity.ok(Map.of("message", "操作成功"));
    }

    @PostMapping("/{id}/reply")
    public ResponseEntity<?> reply(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            String content = body.get("content") == null ? null : String.valueOf(body.get("content"));
            return ResponseEntity.ok(reviewService.reply(id, content));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        List<Review> reviews = reviewService.filter(null, null, null, null, null, null);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("id,attractionName,username,rating,status,tags,content,officialReply,createdAt\n");
        for (Review r : reviews) {
            sb.append(csv(r.getId() == null ? "" : String.valueOf(r.getId()))).append(',');
            sb.append(csv(r.getAttractionName())).append(',');
            sb.append(csv(r.getUsername())).append(',');
            sb.append(csv(r.getRating() == null ? "" : String.valueOf(r.getRating()))).append(',');
            sb.append(csv(r.getStatus())).append(',');
            sb.append(csv(r.getTags())).append(',');
            sb.append(csv(r.getContent())).append(',');
            sb.append(csv(r.getOfficialReply())).append(',');
            sb.append(csv(r.getCreatedAt() == null ? "" : r.getCreatedAt().format(fmt))).append('\n');
        }
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=reviews.csv");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    private String csv(String value) {
        if (value == null) {
            value = "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
