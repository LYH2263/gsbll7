package com.huangshan.platform.repository;

import com.huangshan.platform.entity.SensitiveWord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SensitiveWordRepository extends JpaRepository<SensitiveWord, Long> {
    List<SensitiveWord> findAllByOrderByCreatedAtDesc();
    Optional<SensitiveWord> findByWord(String word);
    boolean existsByWord(String word);
}
