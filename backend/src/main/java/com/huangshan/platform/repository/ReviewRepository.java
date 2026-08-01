package com.huangshan.platform.repository;

import com.huangshan.platform.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByAttractionIdAndStatusOrderByCreatedAtDesc(Long attractionId, String status);

    List<Review> findByUsernameOrderByCreatedAtDesc(String username);

    List<Review> findByStatusAndFeaturedTrueOrderByFeatureWeightDescCreatedAtDesc(String status);

    List<Review> findByAttractionIdAndStatusAndFeaturedTrueOrderByFeatureWeightDescCreatedAtDesc(
            Long attractionId, String status);

    List<Review> findByCreatedAtBetweenOrderByCreatedAtDesc(LocalDateTime start, LocalDateTime end);

    List<Review> findByRatingLessThanEqualAndCreatedAtBetweenOrderByCreatedAtDesc(
            Integer rating, LocalDateTime start, LocalDateTime end);

    long countBySensitiveHitTrueAndCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    long countBySensitiveHitTrueAndStatusAndCreatedAtBetween(
            String status, LocalDateTime start, LocalDateTime end);

    @Query("SELECT r FROM Review r WHERE " +
            "(:attractionId IS NULL OR r.attractionId = :attractionId) AND " +
            "(:rating IS NULL OR r.rating = :rating) AND " +
            "(:status IS NULL OR r.status = :status) AND " +
            "(:tag IS NULL OR r.tags LIKE CONCAT('%', :tag, '%')) AND " +
            "(:keyword IS NULL OR LOWER(r.content) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(r.username) LIKE LOWER(CONCAT('%', :keyword, '%'))) AND " +
            "(:startTime IS NULL OR r.createdAt >= :startTime) AND " +
            "(:endTime IS NULL OR r.createdAt <= :endTime) " +
            "ORDER BY r.createdAt DESC")
    Page<Review> search(@Param("attractionId") Long attractionId,
                        @Param("rating") Integer rating,
                        @Param("status") String status,
                        @Param("tag") String tag,
                        @Param("keyword") String keyword,
                        @Param("startTime") java.time.LocalDateTime startTime,
                        @Param("endTime") java.time.LocalDateTime endTime,
                        Pageable pageable);

    long countByStatus(String status);

    List<Review> findByStatus(String status);
}
