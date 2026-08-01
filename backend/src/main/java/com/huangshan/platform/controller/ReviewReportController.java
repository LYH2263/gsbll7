package com.huangshan.platform.controller;

import com.huangshan.platform.service.ReviewReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/review-reports")
@CrossOrigin(origins = "*")
public class ReviewReportController {

    @Autowired
    private ReviewReportService reportService;

    @GetMapping
    public List<Map<String, Object>> list(@RequestParam(required = false) String status) {
        return reportService.listReports(status);
    }

    @PostMapping("/{id}/handle")
    public Object handle(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return reportService.handleReport(id, body.get("action"), body.get("admin"), body.get("remark"));
    }
}
