package com.huangshan.platform.controller;

import com.huangshan.platform.entity.ReplyTemplate;
import com.huangshan.platform.repository.ReplyTemplateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/reply-templates")
@CrossOrigin(origins = "*")
public class ReplyTemplateController {

    @Autowired
    private ReplyTemplateRepository replyTemplateRepository;

    @GetMapping
    public List<ReplyTemplate> list() {
        return replyTemplateRepository.findAll();
    }

    @PostMapping
    public ReplyTemplate create(@RequestBody ReplyTemplate template) {
        return replyTemplateRepository.save(template);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return replyTemplateRepository.findById(id).<ResponseEntity<?>>map(template -> {
            if (body.containsKey("title")) {
                template.setTitle(body.get("title") == null ? null : String.valueOf(body.get("title")));
            }
            if (body.containsKey("content")) {
                template.setContent(body.get("content") == null ? null : String.valueOf(body.get("content")));
            }
            return ResponseEntity.ok(replyTemplateRepository.save(template));
        }).orElseGet(() -> ResponseEntity.badRequest().body(Map.of("message", "模板不存在")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        replyTemplateRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "删除成功"));
    }
}
