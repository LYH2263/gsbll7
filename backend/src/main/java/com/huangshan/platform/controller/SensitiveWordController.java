package com.huangshan.platform.controller;

import com.huangshan.platform.entity.SensitiveWord;
import com.huangshan.platform.service.SensitiveWordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sensitive-words")
@CrossOrigin(origins = "*")
public class SensitiveWordController {

    @Autowired
    private SensitiveWordService service;

    @GetMapping
    public ResponseEntity<List<SensitiveWord>> list() {
        return ResponseEntity.ok(service.getAll());
    }

    @PostMapping
    public ResponseEntity<SensitiveWord> add(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(service.add(body.get("word")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
