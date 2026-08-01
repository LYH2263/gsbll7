package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReputationTask;
import com.huangshan.platform.service.ReputationTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reputation-tasks")
@CrossOrigin(origins = "*")
public class ReputationTaskController {

    @Autowired
    private ReputationTaskService service;

    @GetMapping
    public ResponseEntity<List<ReputationTask>> list() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/attraction/{attractionId}")
    public ResponseEntity<List<ReputationTask>> byAttraction(@PathVariable Long attractionId) {
        return ResponseEntity.ok(service.getByAttraction(attractionId));
    }

    @GetMapping("/{id}/progress")
    public ResponseEntity<Map<String, Object>> progress(@PathVariable Long id) {
        return ResponseEntity.ok(service.getTaskProgress(id));
    }

    @PostMapping
    public ResponseEntity<ReputationTask> create(@RequestBody ReputationTask task) {
        return ResponseEntity.ok(service.create(task));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReputationTask> update(@PathVariable Long id, @RequestBody ReputationTask task) {
        return ResponseEntity.ok(service.update(id, task));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
