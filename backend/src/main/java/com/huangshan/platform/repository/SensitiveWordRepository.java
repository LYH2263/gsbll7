package com.huangshan.platform.repository;

import com.huangshan.platform.entity.SensitiveWord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SensitiveWordRepository extends JpaRepository<SensitiveWord, Long> {
    boolean existsByWord(String word);
}
