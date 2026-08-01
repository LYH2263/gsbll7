package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReviewTask;
import com.huangshan.platform.service.ReviewTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/review-tasks")
@CrossOrigin(origins = "*")
public class ReviewTaskController {

    @Autowired
    private ReviewTaskService taskService;

    @GetMapping
    public List<Map<String, Object>> list() {
        return taskService.list();
    }

    @PostMapping
    public ReviewTask create(@RequestBody ReviewTask task) {
        return taskService.create(task);
    }

    @PutMapping("/{id}")
    public ReviewTask update(@PathVariable Long id, @RequestBody ReviewTask task) {
        return taskService.update(id, task);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        taskService.delete(id);
        return Map.of("success", true);
    }
}
