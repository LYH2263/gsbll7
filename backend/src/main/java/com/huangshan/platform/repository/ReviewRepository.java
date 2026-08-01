package com.huangshan.platform.repository;

import com.huangshan.platform.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long>, JpaSpecificationExecutor<Review> {

    List<Review> findByAttractionIdAndStatusOrderByCreatedAtDesc(Long attractionId, String status);

    List<Review> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Review> findByStatusOrderByCreatedAtDesc(String status);

    long countByAttractionIdAndStatus(Long attractionId, String status);

    boolean existsByUserIdAndAttractionId(Long userId, Long attractionId);
}
