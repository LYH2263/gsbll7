package com.huangshan.platform.repository;

import com.huangshan.platform.entity.HelpfulVote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HelpfulVoteRepository extends JpaRepository<HelpfulVote, Long> {
    Optional<HelpfulVote> findByReviewIdAndUsername(Long reviewId, String username);
    long countByReviewId(Long reviewId);
    boolean existsByReviewIdAndUsername(Long reviewId, String username);
}
