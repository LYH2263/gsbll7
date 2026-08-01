package com.huangshan.platform.controller;

import com.huangshan.platform.entity.SensitiveWord;
import com.huangshan.platform.repository.SensitiveWordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sensitive-words")
@CrossOrigin(origins = "*")
public class SensitiveWordController {

    @Autowired
    private SensitiveWordRepository repository;

    @GetMapping
    public List<SensitiveWord> list() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @PostMapping
    public SensitiveWord create(@RequestBody SensitiveWord word) {
        if (word.getWord() == null || word.getWord().isBlank()) {
            throw new RuntimeException("敏感词不能为空");
        }
        if (repository.existsByWord(word.getWord().trim())) {
            throw new RuntimeException("敏感词已存在");
        }
        word.setId(null);
        word.setWord(word.getWord().trim());
        return repository.save(word);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        repository.deleteById(id);
        return Map.of("success", true);
    }
}
