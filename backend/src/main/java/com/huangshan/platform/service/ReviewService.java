package com.huangshan.platform.service;

import com.huangshan.platform.dto.PageResult;
import com.huangshan.platform.dto.ReviewRequest;
import com.huangshan.platform.entity.*;
import com.huangshan.platform.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewService {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private ReviewReplyRepository replyRepository;
    @Autowired
    private SensitiveWordRepository sensitiveWordRepository;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private ReviewContentService contentService;

    public static class SubmitResult {
        private boolean success;
        private String message;
        private String status;
        private Review review;

        public SubmitResult(boolean success, String message, String status, Review review) {
            this.success = success;
            this.message = message;
            this.status = status;
            this.review = review;
        }
        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public String getStatus() { return status; }
        public Review getReview() { return review; }
    }

    public boolean isValidRating(Integer rating) {
        return rating != null && rating >= MIN_RATING && rating <= MAX_RATING;
    }

    public List<String> findMatchedSensitiveWords(String content) {
        if (content == null || content.isBlank()) return Collections.emptyList();
        List<String> words = sensitiveWordRepository.findAll().stream()
                .map(SensitiveWord::getWord)
                .filter(w -> w != null && !w.isBlank())
                .toList();
        String lower = content.toLowerCase();
        return words.stream()
                .filter(w -> lower.contains(w.toLowerCase()))
                .collect(Collectors.toList());
    }

    @Transactional
    public SubmitResult submitReview(ReviewRequest req) {
        if (req.getAttractionId() == null || req.getUsername() == null || req.getUsername().isBlank()) {
            return new SubmitResult(false, "评价信息不完整", null, null);
        }
        if (!isValidRating(req.getRating())) {
            return new SubmitResult(false, "评分必须为 1～5 的整数", null, null);
        }
        String content = req.getContent() == null ? "" : req.getContent().trim();
        if (content.isEmpty()) {
            return new SubmitResult(false, "请填写评价内容", null, null);
        }
        if (content.length() > 500) {
            return new SubmitResult(false, "评价内容不能超过 500 字", null, null);
        }

        List<String> matched = findMatchedSensitiveWords(content);
        String status = matched.isEmpty() ? "APPROVED" : "PENDING";

        Review review = new Review();
        review.setAttractionId(req.getAttractionId());
        review.setAttractionName(req.getAttractionName());
        review.setAttractionImage(req.getAttractionImage());
        review.setUsername(req.getUsername());
        review.setUserAvatar(req.getUserAvatar());
        review.setOrderNo(req.getOrderNo());
        review.setRating(req.getRating());
        review.setContent(content);
        review.setTags(joinTags(req.getTags()));
        review.setStatus(status);
        if (!matched.isEmpty()) {
            review.setSensitiveHit(true);
            review.setMatchedWords(String.join(",", matched));
        } else {
            review.setSensitiveHit(false);
        }
        if (req.getRating() <= 2) {
            review.setClosureStatus("PENDING");
        }
        Review saved = reviewRepository.save(review);

        if (!matched.isEmpty()) {
            return new SubmitResult(true,
                    "评价包含敏感词（" + String.join("、", matched) + "），已提交审核，请耐心等待", "PENDING", saved);
        }
        return new SubmitResult(true, "评价提交成功", "APPROVED", saved);
    }

    public Map<String, Object> getAttractionReviewData(Long attractionId) {
        List<Review> reviews = reviewRepository
                .findByAttractionIdAndStatusOrderByCreatedAtDesc(attractionId, "APPROVED");

        double average = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        average = Math.round(average * 10.0) / 10.0;

        Map<Integer, Long> distribution = new HashMap<>();
        for (int i = 1; i <= 5; i++) distribution.put(i, 0L);
        for (Review r : reviews) {
            distribution.merge(r.getRating(), 1L, Long::sum);
        }

        List<Long> ids = reviews.stream().map(Review::getId).toList();
        Map<Long, ReviewReply> replyMap = new HashMap<>();
        if (!ids.isEmpty()) {
            for (ReviewReply reply : replyRepository.findByReviewIdIn(ids)) {
                replyMap.put(reply.getReviewId(), reply);
            }
        }

        List<Map<String, Object>> list = new ArrayList<>();
        for (Review r : reviews) {
            Map<String, Object> item = toReviewMap(r);
            ReviewReply reply = replyMap.get(r.getId());
            item.put("reply", reply == null ? null : toReplyMap(reply));
            list.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("average", average);
        result.put("count", reviews.size());
        result.put("distribution", distribution);
        result.put("list", list);
        return result;
    }

    public List<Map<String, Object>> getUserReviews(String username) {
        return reviewRepository.findByUsernameOrderByCreatedAtDesc(username).stream()
                .map(r -> {
                    Map<String, Object> item = toReviewMap(r);
                    replyRepository.findByReviewId(r.getId())
                            .ifPresent(reply -> item.put("reply", toReplyMap(reply)));
                    if (!item.containsKey("reply")) item.put("reply", null);
                    return item;
                }).toList();
    }

    public PageResult<Map<String, Object>> searchReviews(Long attractionId, Integer rating,
                                                         String status, String tag,
                                                         String keyword, String startTime,
                                                         String endTime, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page - 1, 0), Math.min(Math.max(size, 1), 100));
        LocalDateTime start = parseTime(startTime, false);
        LocalDateTime end = parseTime(endTime, true);

        Page<Review> result = reviewRepository.search(
                attractionId, rating, emptyToNull(status), emptyToNull(tag),
                emptyToNull(keyword), start, end, pageable);

        List<Long> ids = result.getContent().stream().map(Review::getId).toList();
        Map<Long, ReviewReply> replyMap = new HashMap<>();
        if (!ids.isEmpty()) {
            for (ReviewReply reply : replyRepository.findByReviewIdIn(ids)) {
                replyMap.put(reply.getReviewId(), reply);
            }
        }

        List<Map<String, Object>> list = result.getContent().stream().map(r -> {
            Map<String, Object> item = toReviewMap(r);
            ReviewReply reply = replyMap.get(r.getId());
            item.put("reply", reply == null ? null : toReplyMap(reply));
            return item;
        }).toList();

        return new PageResult<>(list, result.getTotalElements(), page, size);
    }

    @Transactional
    public Review updateStatus(Long id, String status, String reason) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        review.setStatus(status);
        review.setHiddenReason(reason);
        Review saved = reviewRepository.save(review);
        if ("APPROVED".equals(status)) {
            contentService.onApproved(saved);
        }
        return saved;
    }

    @Transactional
    public int batchUpdateStatus(List<Long> ids, String status, String reason) {
        if (ids == null || ids.isEmpty()) return 0;
        List<Review> reviews = reviewRepository.findAllById(ids);
        for (Review r : reviews) {
            r.setStatus(status);
            r.setHiddenReason(reason);
        }
        reviewRepository.saveAll(reviews);
        if ("APPROVED".equals(status)) {
            reviews.forEach(contentService::onApproved);
        }
        return reviews.size();
    }

    @Transactional
    public ReviewReply reply(Long reviewId, String admin, String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new RuntimeException("回复内容不能为空");
        }
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (!"APPROVED".equals(review.getStatus())) {
            throw new RuntimeException("仅已通过的评价可以回复");
        }
        Optional<ReviewReply> existing = replyRepository.findByReviewId(reviewId);
        ReviewReply reply = existing.orElseGet(ReviewReply::new);
        reply.setReviewId(reviewId);
        reply.setAdmin(admin == null || admin.isBlank() ? "管理员" : admin);
        reply.setContent(content.trim());
        ReviewReply saved = replyRepository.save(reply);
        notificationService.push(review.getUsername(), "REPLY",
                "您的评价收到官方回复",
                "您对「" + review.getAttractionName() + "」的评价有新的官方回复。",
                reviewId);
        return saved;
    }

    @Transactional
    public void deleteReply(Long reviewId) {
        replyRepository.findByReviewId(reviewId).ifPresent(replyRepository::delete);
    }

    @Transactional
    public void deleteUserReview(Long id, String username) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (username == null || !username.equals(review.getUsername())) {
            throw new RuntimeException("无权删除他人评价");
        }
        replyRepository.findByReviewId(id).ifPresent(replyRepository::delete);
        reviewRepository.delete(review);
    }

    public String exportReviewsCsv(Long attractionId, Integer rating, String status,
                                   String tag, String keyword, String startTime, String endTime) {
        PageResult<Map<String, Object>> page = searchReviews(attractionId, rating, status, tag,
                keyword, startTime, endTime, 1, 10000);
        StringBuilder sb = new StringBuilder();
        sb.append("ID,景点,用户,评分,标签,状态,评价内容,官方回复,回复人,订单号,提交时间\n");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (Map<String, Object> r : page.getList()) {
            sb.append(csv(r.get("id"))).append(",")
              .append(csv(r.get("attractionName"))).append(",")
              .append(csv(r.get("username"))).append(",")
              .append(csv(r.get("rating"))).append(",")
              .append(csv(joinTagsList(toStringList(r.get("tags"))))).append(",")
              .append(csv(statusText(toString(r.get("status"))))).append(",")
              .append(csv(r.get("content"))).append(",");
            Object replyObj = r.get("reply");
            if (replyObj instanceof Map<?, ?> m) {
                sb.append(csv(m.get("content"))).append(",").append(csv(m.get("admin"))).append(",");
            } else {
                sb.append(",,");
            }
            sb.append(csv(r.get("orderNo"))).append(",").append(csv(r.get("createdAt"))).append("\n");
        }
        return sb.toString();
    }

    private String joinTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) return null;
        return String.join(",", tags.stream().filter(t -> t != null && !t.isBlank()).toList());
    }

    private List<String> splitTags(String tags) {
        if (tags == null || tags.isBlank()) return Collections.emptyList();
        return Arrays.stream(tags.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
    }

    private Map<String, Object> toReviewMap(Review r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("attractionId", r.getAttractionId());
        m.put("attractionName", r.getAttractionName());
        m.put("attractionImage", r.getAttractionImage());
        m.put("userId", r.getUserId());
        m.put("username", r.getUsername());
        m.put("userAvatar", r.getUserAvatar());
        m.put("orderNo", r.getOrderNo());
        m.put("rating", r.getRating());
        m.put("content", r.getContent());
        m.put("tags", splitTags(r.getTags()));
        m.put("status", r.getStatus());
        m.put("hiddenReason", r.getHiddenReason());
        m.put("sensitiveHit", Boolean.TRUE.equals(r.getSensitiveHit()));
        m.put("matchedWords", splitTags(r.getMatchedWords()));
        m.put("closureStatus", r.getClosureStatus());
        m.put("assignee", r.getAssignee());
        m.put("closureRemark", r.getClosureRemark());
        m.put("closedAt", r.getClosedAt() != null ? r.getClosedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        m.put("featured", Boolean.TRUE.equals(r.getFeatured()));
        m.put("featureWeight", r.getFeatureWeight() == null ? 0 : r.getFeatureWeight());
        m.put("featurePosition", r.getFeaturePosition());
        m.put("helpfulCount", r.getHelpfulCount() == null ? 0 : r.getHelpfulCount());
        m.put("qualityScore", r.getQualityScore() == null ? 0 : r.getQualityScore());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        return m;
    }

    private Map<String, Object> toReplyMap(ReviewReply reply) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", reply.getId());
        m.put("reviewId", reply.getReviewId());
        m.put("admin", reply.getAdmin());
        m.put("content", reply.getContent());
        m.put("createdAt", reply.getCreatedAt() != null ? reply.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        return m;
    }

    private LocalDateTime parseTime(String value, boolean endOfDay) {
        if (value == null || value.isBlank()) return null;
        try {
            if (value.length() <= 10) {
                return endOfDay ? LocalDateTime.parse(value + "T23:59:59")
                        : LocalDateTime.parse(value + "T00:00:00");
            }
            return LocalDateTime.parse(value.replace(" ", "T"));
        } catch (Exception e) {
            return null;
        }
    }

    private String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    private String csv(Object o) {
        if (o == null) return "";
        String s = String.valueOf(o).replace("\"", "\"\"");
        return "\"" + s + "\"";
    }

    private String toString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    @SuppressWarnings("unchecked")
    private List<String> toStringList(Object o) {
        if (o instanceof List<?> l) return (List<String>) l;
        return Collections.emptyList();
    }

    private String joinTagsList(List<String> tags) {
        return tags == null ? "" : String.join("、", tags);
    }

    private String statusText(String s) {
        if (s == null) return "";
        return switch (s) {
            case "PENDING" -> "待审核";
            case "APPROVED" -> "已通过";
            case "HIDDEN" -> "已隐藏";
            default -> s;
        };
    }
}
