package com.huangshan.platform.service;

import com.huangshan.platform.entity.SensitiveWord;
import com.huangshan.platform.repository.SensitiveWordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SensitiveWordService {

    @Autowired
    private SensitiveWordRepository sensitiveWordRepository;

    public List<SensitiveWord> getAll() {
        return sensitiveWordRepository.findAll();
    }

    @Transactional
    public SensitiveWord add(String word) {
        if (word == null || word.trim().isEmpty()) {
            throw new IllegalArgumentException("敏感词不能为空");
        }
        String trimmed = word.trim();
        if (sensitiveWordRepository.existsByWord(trimmed)) {
            throw new IllegalArgumentException("敏感词已存在");
        }
        SensitiveWord sw = new SensitiveWord();
        sw.setWord(trimmed);
        return sensitiveWordRepository.save(sw);
    }

    @Transactional
    public void delete(Long id) {
        sensitiveWordRepository.deleteById(id);
    }

    public boolean containsSensitiveWord(String content) {
        if (content == null || content.isEmpty()) {
            return false;
        }
        List<SensitiveWord> words = sensitiveWordRepository.findAll();
        String lower = content.toLowerCase();
        for (SensitiveWord sw : words) {
            if (lower.contains(sw.getWord().toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}
