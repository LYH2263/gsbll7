package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReplyTemplate;
import com.huangshan.platform.repository.ReplyTemplateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reply-templates")
@CrossOrigin(origins = "*")
public class ReplyTemplateController {

    @Autowired
    private ReplyTemplateRepository repository;

    @GetMapping
    public List<ReplyTemplate> list() {
        return repository.findAllByOrderByUpdatedAtDesc();
    }

    @PostMapping
    public ReplyTemplate create(@RequestBody ReplyTemplate template) {
        template.setId(null);
        return repository.save(template);
    }

    @PutMapping("/{id}")
    public ReplyTemplate update(@PathVariable Long id, @RequestBody ReplyTemplate template) {
        ReplyTemplate existing = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("模板不存在"));
        existing.setTitle(template.getTitle());
        existing.setContent(template.getContent());
        existing.setCategory(template.getCategory());
        return repository.save(existing);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        repository.deleteById(id);
        return Map.of("success", true);
    }
}
