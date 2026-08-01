package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewTask;
import com.huangshan.platform.repository.ReviewRepository;
import com.huangshan.platform.repository.ReviewTaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ReviewTaskService {

    @Autowired
    private ReviewTaskRepository taskRepository;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private NotificationService notificationService;

    public List<Map<String, Object>> list() {
        List<ReviewTask> tasks = taskRepository.findAllByOrderByCreatedAtDesc();
        LocalDate today = LocalDate.now();
        for (ReviewTask t : tasks) {
            if (t.getAssignee() != null && t.getDueDate() != null
                    && "IN_PROGRESS".equals(t.getStatus())
                    && !t.getDueDate().isBefore(today)
                    && !t.getDueDate().isAfter(today.plusDays(2))) {
                notificationService.push(t.getAssignee(), "TASK_DUE",
                        "口碑改善任务即将到期",
                        "任务「" + t.getTitle() + "」将于 " + t.getDueDate() + " 到期，请及时跟进。",
                        t.getId());
            }
        }
        return tasks.stream().map(this::toMap).toList();
    }

    @Transactional
    public ReviewTask create(ReviewTask task) {
        task.setId(null);
        if (task.getStatus() == null) task.setStatus("IN_PROGRESS");
        ReviewTask saved = taskRepository.save(task);
        if (saved.getAssignee() != null) {
            notificationService.push(saved.getAssignee(), "TASK",
                    "您有新的口碑改善任务",
                    "任务「" + saved.getTitle() + "」已分配给您，请在 " + saved.getDueDate() + " 前完成。",
                    saved.getId());
        }
        return saved;
    }

    @Transactional
    public ReviewTask update(Long id, ReviewTask input) {
        ReviewTask task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("任务不存在"));
        if (input.getTitle() != null) task.setTitle(input.getTitle());
        if (input.getDescription() != null) task.setDescription(input.getDescription());
        if (input.getTargetAvg() != null) task.setTargetAvg(input.getTargetAvg());
        if (input.getTargetGoodRate() != null) task.setTargetGoodRate(input.getTargetGoodRate());
        if (input.getDueDate() != null) task.setDueDate(input.getDueDate());
        if (input.getAssignee() != null) task.setAssignee(input.getAssignee());
        if (input.getStatus() != null) task.setStatus(input.getStatus());
        return taskRepository.save(task);
    }

    @Transactional
    public void delete(Long id) {
        taskRepository.deleteById(id);
    }

    /** 任务进度：实时计算关联景点当前均分、好评率与差评闭环情况。 */
    private Map<String, Object> toMap(ReviewTask t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("attractionId", t.getAttractionId());
        m.put("attractionName", t.getAttractionName());
        m.put("title", t.getTitle());
        m.put("description", t.getDescription());
        m.put("targetAvg", t.getTargetAvg());
        m.put("targetGoodRate", t.getTargetGoodRate());
        m.put("dueDate", t.getDueDate());
        m.put("assignee", t.getAssignee());
        m.put("status", t.getStatus());
        m.put("createdAt", t.getCreatedAt());

        List<Review> reviews = reviewRepository
                .findByAttractionIdAndStatusOrderByCreatedAtDesc(t.getAttractionId(), "APPROVED");
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        long good = reviews.stream().filter(r -> r.getRating() >= 4).count();
        double goodRate = reviews.isEmpty() ? 0.0 : Math.round(good * 1000.0 / reviews.size()) / 10.0;
        m.put("currentAvg", Math.round(avg * 10.0) / 10.0);
        m.put("currentGoodRate", goodRate);
        m.put("reviewCount", reviews.size());

        List<Review> negatives = reviewRepository.findByRatingLessThanEqualAndCreatedAtBetweenOrderByCreatedAtDesc(
                2, LocalDateTime.now().minusDays(90), LocalDateTime.now());
        long negForAttraction = negatives.stream().filter(r -> r.getAttractionId().equals(t.getAttractionId())).count();
        long closedForAttraction = negatives.stream()
                .filter(r -> r.getAttractionId().equals(t.getAttractionId()))
                .filter(r -> "CLOSED".equals(r.getClosureStatus())).count();
        m.put("negativeCount", negForAttraction);
        m.put("negativeClosed", closedForAttraction);

        boolean avgMet = t.getTargetAvg() == null || avg >= t.getTargetAvg();
        boolean rateMet = t.getTargetGoodRate() == null || goodRate >= t.getTargetGoodRate();
        m.put("targetMet", avgMet && rateMet);

        boolean overdue = t.getDueDate() != null
                && t.getDueDate().isBefore(LocalDate.now())
                && !"DONE".equals(t.getStatus());
        m.put("overdue", overdue);
        return m;
    }
}
