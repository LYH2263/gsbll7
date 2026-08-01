package com.huangshan.platform.controller;

import com.huangshan.platform.entity.PointRecord;
import com.huangshan.platform.repository.PointRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/points")
@CrossOrigin(origins = "*")
public class PointController {

    @Autowired
    private PointRecordRepository pointRecordRepository;

    @GetMapping
    public Map<String, Object> byUser(@RequestParam String username) {
        List<PointRecord> records = pointRecordRepository.findByUsernameOrderByCreatedAtDesc(username);
        int total = records.stream().mapToInt(PointRecord::getPoints).sum();
        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("records", records);
        return result;
    }
}
