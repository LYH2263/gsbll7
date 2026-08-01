package com.huangshan.platform.service;

import com.huangshan.platform.entity.ReplyTemplate;
import com.huangshan.platform.repository.ReplyTemplateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReplyTemplateService {

    @Autowired
    private ReplyTemplateRepository repository;

    public List<ReplyTemplate> getAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public ReplyTemplate create(ReplyTemplate template) {
        if (template.getTitle() == null || template.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("模板标题不能为空");
        }
        if (template.getContent() == null || template.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("模板内容不能为空");
        }
        return repository.save(template);
    }

    @Transactional
    public ReplyTemplate update(Long id, ReplyTemplate template) {
        ReplyTemplate existing = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("模板不存在"));
        if (template.getTitle() != null) existing.setTitle(template.getTitle());
        if (template.getContent() != null) existing.setContent(template.getContent());
        return repository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }
}
