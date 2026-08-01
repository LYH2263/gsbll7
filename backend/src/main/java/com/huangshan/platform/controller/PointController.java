package com.huangshan.platform.controller;

import com.huangshan.platform.service.PointService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/points")
@CrossOrigin(origins = "*")
public class PointController {

    @Autowired
    private PointService pointService;

    @GetMapping
    public Map<String, Object> points(@RequestParam String username) {
        Map<String, Object> result = new HashMap<>();
        result.put("records", pointService.list(username));
        result.put("total", pointService.totalPoints(username));
        return result;
    }
}
