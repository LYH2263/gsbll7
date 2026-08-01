package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReplyTemplate;
import com.huangshan.platform.service.ReplyTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reply-templates")
@CrossOrigin(origins = "*")
public class ReplyTemplateController {

    @Autowired
    private ReplyTemplateService service;

    @GetMapping
    public ResponseEntity<List<ReplyTemplate>> list() {
        return ResponseEntity.ok(service.getAll());
    }

    @PostMapping
    public ResponseEntity<ReplyTemplate> create(@RequestBody ReplyTemplate template) {
        return ResponseEntity.ok(service.create(template));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReplyTemplate> update(@PathVariable Long id, @RequestBody ReplyTemplate template) {
        return ResponseEntity.ok(service.update(id, template));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
