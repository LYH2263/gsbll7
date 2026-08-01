package com.huangshan.platform.controller;

import com.huangshan.platform.entity.SensitiveWord;
import com.huangshan.platform.repository.SensitiveWordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/sensitive-words")
@CrossOrigin(origins = "*")
public class SensitiveWordController {

    @Autowired
    private SensitiveWordRepository sensitiveWordRepository;

    @GetMapping
    public List<SensitiveWord> list() {
        return sensitiveWordRepository.findAll();
    }

    @PostMapping
    public SensitiveWord create(@RequestBody Map<String, Object> body) {
        SensitiveWord word = new SensitiveWord();
        word.setWord(body.get("word") == null ? null : String.valueOf(body.get("word")));
        return sensitiveWordRepository.save(word);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        sensitiveWordRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "删除成功"));
    }
}
