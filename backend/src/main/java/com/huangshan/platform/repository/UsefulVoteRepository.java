package com.huangshan.platform.repository;

import com.huangshan.platform.entity.UsefulVote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UsefulVoteRepository extends JpaRepository<UsefulVote, Long> {
    long countByReviewId(Long reviewId);

    boolean existsByReviewIdAndUsername(Long reviewId, String username);

    void deleteByReviewIdAndUsername(Long reviewId, String username);

    List<UsefulVote> findByUsername(String username);
}
