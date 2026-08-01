package com.huangshan.platform.service;

import com.huangshan.platform.entity.*;
import com.huangshan.platform.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewDistributionService {

    /** 精选展示位：景点详情精华区 */
    public static final String SLOT_DETAIL = "detail";
    /** 精选展示位：首页口碑轮播 */
    public static final String SLOT_HOME = "home";

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private UsefulVoteRepository usefulVoteRepository;

    @Autowired
    private ImprovementTaskRepository improvementTaskRepository;

    @Autowired
    private AttractionRepository attractionRepository;

    @Autowired
    private IncentiveService incentiveService;

    private double round1(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    // ---------------- 质量分 ----------------

    /**
     * 质量分规则（0~100，用于精选候选排序）：
     *   评分基础分 = rating × 10（10~50）
     *   正文长度：≥50 字 +20；≥20 字 +10；其余 +5
     *   含运营标签 +10
     *   有用数加成 = min(有用数 × 2, 20)
     *   已被官方回复 +5
     *   已隐藏评价不参与（返回 0）；结果 100 封顶
     */
    public int qualityScore(Review review) {
        if (Review.STATUS_HIDDEN.equals(review.getStatus())) {
            return 0;
        }
        int score = review.getRating() * 10;
        int length = review.getContent() == null ? 0 : review.getContent().length();
        score += length >= 50 ? 20 : (length >= 20 ? 10 : 5);
        if (review.getTags() != null && !review.getTags().isEmpty()) {
            score += 10;
        }
        score += (int) Math.min(usefulVoteRepository.countByReviewId(review.getId()) * 2, 20);
        if (review.getOfficialReply() != null && !review.getOfficialReply().isEmpty()) {
            score += 5;
        }
        return Math.min(score, 100);
    }

    // ---------------- 精选评价 ----------------

    /** 设为/取消精选（仅已通过评价），配置权重与展示位 */
    public Review setFeatured(Long id, boolean featured, Integer weight, List<String> slots) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (featured && !Review.STATUS_APPROVED.equals(review.getStatus())) {
            throw new IllegalStateException("仅审核通过的评价可设为精选");
        }
        review.setFeatured(featured);
        if (featured) {
            review.setFeaturedWeight(weight == null ? 0 : weight);
            List<String> valid = (slots == null ? List.<String>of() : slots).stream()
                    .filter(s -> SLOT_DETAIL.equals(s) || SLOT_HOME.equals(s))
                    .distinct()
                    .collect(Collectors.toList());
            review.setFeaturedSlots(String.join(",", valid));
            // 精选奖励积分 + 通知作者
            incentiveService.grantPoints(review.getUsername(),
                    IncentiveService.POINTS_FEATURED_BONUS, PointsRecord.REASON_FEATURED_BONUS, review.getId());
            incentiveService.notify(review.getUsername(), Notification.TYPE_FEATURED,
                    "您的评价被设为精选", "您在「" + attractionName(review.getAttractionId())
                            + "」的评价被运营设为精选，将获得更多展示机会，并奖励 20 积分。", review.getId());
        } else {
            review.setFeaturedWeight(0);
            review.setFeaturedSlots(null);
        }
        return reviewRepository.save(review);
    }

    private String attractionName(Long attractionId) {
        return attractionRepository.findById(attractionId).map(Attraction::getName).orElse("未知景点");
    }

    /** 精选候选（已通过、未精选），按质量分降序 */
    public List<Map<String, Object>> featuredCandidates() {
        return reviewRepository.findAll().stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()) && !Boolean.TRUE.equals(r.getFeatured()))
                .map(r -> {
                    Map<String, Object> view = new HashMap<String, Object>();
                    view.put("review", r);
                    view.put("qualityScore", qualityScore(r));
                    view.put("usefulCount", usefulVoteRepository.countByReviewId(r.getId()));
                    view.put("attractionName", attractionName(r.getAttractionId()));
                    return view;
                })
                .sorted(Comparator.comparingInt(v -> -((Number) v.get("qualityScore")).intValue()))
                .collect(Collectors.toList());
    }

    /** 精选流（用户端）：仅精选且已通过，按展示位/标签/景点筛选，权重降序 */
    public List<Map<String, Object>> featuredList(Long attractionId, String slot, String tag) {
        return reviewRepository.findAll().stream()
                .filter(r -> Boolean.TRUE.equals(r.getFeatured()) && Review.STATUS_APPROVED.equals(r.getStatus()))
                .filter(r -> attractionId == null || attractionId.equals(r.getAttractionId()))
                .filter(r -> slot == null || slot.isEmpty()
                        || (r.getFeaturedSlots() != null && Arrays.asList(r.getFeaturedSlots().split(",")).contains(slot)))
                .filter(r -> tag == null || tag.isEmpty()
                        || (r.getTags() != null && Arrays.asList(r.getTags().split(",")).contains(tag)))
                .map(r -> {
                    Map<String, Object> view = new HashMap<String, Object>();
                    view.put("review", r);
                    view.put("usefulCount", usefulVoteRepository.countByReviewId(r.getId()));
                    view.put("attractionName", attractionName(r.getAttractionId()));
                    return view;
                })
                .sorted(Comparator.comparingInt(v -> -(((Review) v.get("review")).getFeaturedWeight() == null
                        ? 0 : ((Review) v.get("review")).getFeaturedWeight())))
                .collect(Collectors.toList());
    }

    // ---------------- 有用数 ----------------

    /** 点/取消「有用」（他人评价，每人一次），返回最新数量与当前状态 */
    @Transactional
    public Map<String, Object> toggleUseful(Long reviewId, String username) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("请先登录");
        }
        if (username.equals(review.getUsername())) {
            throw new IllegalArgumentException("不能对自己的评价点有用");
        }
        boolean voted;
        if (usefulVoteRepository.existsByReviewIdAndUsername(reviewId, username)) {
            usefulVoteRepository.deleteByReviewIdAndUsername(reviewId, username);
            voted = false;
        } else {
            UsefulVote vote = new UsefulVote();
            vote.setReviewId(reviewId);
            vote.setUsername(username.trim());
            usefulVoteRepository.save(vote);
            voted = true;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("count", usefulVoteRepository.countByReviewId(reviewId));
        result.put("voted", voted);
        return result;
    }

    // ---------------- 口碑改善任务 ----------------

    /** 任务列表：附带当前进度（均分/好评率）、差评未闭环数与状态（已达标/已到期/进行中） */
    public List<Map<String, Object>> listTasks() {
        checkTaskDeadlineNotifications();
        return improvementTaskRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toTaskView)
                .collect(Collectors.toList());
    }

    private Map<String, Object> toTaskView(ImprovementTask task) {
        List<Review> approved = reviewRepository.findAll().stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .filter(r -> r.getAttractionId().equals(task.getAttractionId()))
                .collect(Collectors.toList());
        double avg = round1(approved.stream().mapToInt(Review::getRating).average().orElse(0));
        long positive = approved.stream().filter(r -> r.getRating() >= 4).count();
        double positiveRate = approved.isEmpty() ? 0 : round1(positive * 100.0 / approved.size());
        long negativeOpen = reviewRepository.findAll().stream()
                .filter(r -> r.getAttractionId().equals(task.getAttractionId()))
                .filter(r -> r.getRating() <= 2 && !"DONE".equals(r.getHandleStatus()))
                .count();

        String status = (avg >= task.getTargetAvg() && positiveRate >= task.getTargetPositiveRate())
                ? "ACHIEVED"
                : (task.getDeadline() != null && LocalDate.now().isAfter(task.getDeadline()) ? "EXPIRED" : "DOING");

        Map<String, Object> view = new HashMap<String, Object>();
        view.put("task", task);
        view.put("attractionName", attractionName(task.getAttractionId()));
        view.put("currentAvg", avg);
        view.put("currentPositiveRate", positiveRate);
        view.put("negativeOpen", negativeOpen);
        view.put("status", status);
        return view;
    }

    public ImprovementTask createTask(ImprovementTask task) {
        if (task.getAttractionId() == null || task.getTargetAvg() == null || task.getTargetPositiveRate() == null
                || task.getDeadline() == null || task.getOwner() == null || task.getOwner().trim().isEmpty()) {
            throw new IllegalArgumentException("景点、目标均分、目标好评率、截止日与负责人均不能为空");
        }
        return improvementTaskRepository.save(task);
    }

    public void deleteTask(Long id) {
        improvementTaskRepository.deleteById(id);
    }

    /** 改善任务到期前 3 天向管理员推送提醒（按任务去重） */
    public void checkTaskDeadlineNotifications() {
        LocalDate threshold = LocalDate.now().plusDays(3);
        improvementTaskRepository.findAll().forEach(task -> {
            if (task.getDeadline() != null && !LocalDate.now().isAfter(task.getDeadline())
                    && !task.getDeadline().isAfter(threshold)) {
                incentiveService.notify("admin", Notification.TYPE_TASK,
                        "改善任务即将到期",
                        "「" + attractionName(task.getAttractionId()) + "」口碑改善任务将于 "
                                + task.getDeadline() + " 到期，请关注进度。", task.getId());
            }
        });
    }

    // ---------------- 种子数据 ----------------

    /** 精选/有用/任务/通知/积分种子（仅在无精选数据时生成） */
    public boolean seedDistributionData() {
        List<Review> approved = reviewRepository.findAll().stream()
                .filter(r -> Review.STATUS_APPROVED.equals(r.getStatus()))
                .collect(Collectors.toList());
        if (approved.isEmpty() || approved.stream().anyMatch(r -> Boolean.TRUE.equals(r.getFeatured()))) {
            return false;
        }
        Random random = new Random(7);
        // 精选：取质量分最高的 6 条，分配权重与展示位
        approved.stream()
                .sorted(Comparator.comparingInt(this::qualityScore).reversed())
                .limit(6)
                .forEach(r -> {
                    r.setFeatured(true);
                    r.setFeaturedWeight(10 - random.nextInt(6));
                    r.setFeaturedSlots(random.nextBoolean() ? "detail,home" : "detail");
                    reviewRepository.save(r);
                    incentiveService.grantPoints(r.getUsername(),
                            IncentiveService.POINTS_FEATURED_BONUS, PointsRecord.REASON_FEATURED_BONUS, r.getId());
                });
        // 有用数：随机投票
        String[] voters = {"traveler01", "hiker_pro", "mountain_fan", "yunhai", "photo_lee", "wanderer"};
        approved.forEach(r -> {
            int votes = random.nextInt(8);
            for (int i = 0; i < votes; i++) {
                String voter = voters[random.nextInt(voters.length)];
                if (!voter.equals(r.getUsername()) && !usefulVoteRepository.existsByReviewIdAndUsername(r.getId(), voter)) {
                    UsefulVote vote = new UsefulVote();
                    vote.setReviewId(r.getId());
                    vote.setUsername(voter);
                    usefulVoteRepository.save(vote);
                }
            }
            // 通过积分补发
            incentiveService.grantPoints(r.getUsername(),
                    IncentiveService.POINTS_REVIEW_APPROVED, PointsRecord.REASON_REVIEW_APPROVED, r.getId());
        });
        // 改善任务：给均分最低的景点建任务
        attractionRepository.findAll().stream().min(Comparator.comparingDouble(a -> {
            List<Review> list = approved.stream().filter(r -> r.getAttractionId().equals(a.getId())).collect(Collectors.toList());
            return list.stream().mapToInt(Review::getRating).average().orElse(5);
        })).ifPresent(attraction -> {
            ImprovementTask task = new ImprovementTask();
            task.setAttractionId(attraction.getId());
            task.setTargetAvg(4.5);
            task.setTargetPositiveRate(90.0);
            task.setDeadline(LocalDate.now().plusDays(2));
            task.setOwner("运营-小李");
            task.setNote("重点跟进差评闭环与服务整改，提升口碑指标。");
            improvementTaskRepository.save(task);
        });
        return true;
    }
}
