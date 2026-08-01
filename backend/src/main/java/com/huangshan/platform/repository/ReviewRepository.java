package com.huangshan.platform.repository;

import com.huangshan.platform.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByAttractionIdOrderByCreatedAtDesc(Long attractionId);

    List<Review> findByAttractionIdAndStatusOrderByCreatedAtDesc(Long attractionId, String status);

    List<Review> findByUserIdOrderByCreatedAtDesc(Long userId);
}
