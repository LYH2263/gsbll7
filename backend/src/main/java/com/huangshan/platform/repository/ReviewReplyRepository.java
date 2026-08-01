package com.huangshan.platform.repository;

import com.huangshan.platform.entity.ReviewReply;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewReplyRepository extends JpaRepository<ReviewReply, Long> {
    Optional<ReviewReply> findByReviewId(Long reviewId);
    List<ReviewReply> findByReviewIdIn(List<Long> reviewIds);
}
