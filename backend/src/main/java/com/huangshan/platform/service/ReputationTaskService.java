package com.huangshan.platform.service;

import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.entity.ReputationTask;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.repository.NotificationRepository;
import com.huangshan.platform.repository.ReputationTaskRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReputationTaskService {

    @Autowired
    private ReputationTaskRepository taskRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    public List<ReputationTask> getAll() {
        return taskRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<ReputationTask> getByAttraction(Long attractionId) {
        return taskRepository.findByAttractionIdOrderByCreatedAtDesc(attractionId);
    }

    @Transactional
    public ReputationTask create(ReputationTask task) {
        ReputationTask saved = taskRepository.save(task);
        Notification n = new Notification();
        n.setTargetRole("ADMIN");
        n.setTitle("新的口碑改善任务");
        n.setContent("针对景点「" + task.getAttractionName() + "」创建了改善任务：" + task.getTitle());
        n.setType("TASK");
        n.setRelatedId(saved.getId());
        notificationRepository.save(n);
        return saved;
    }

    @Transactional
    public ReputationTask update(Long id, ReputationTask data) {
        ReputationTask existing = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("任务不存在"));
        if (data.getTitle() != null) existing.setTitle(data.getTitle());
        if (data.getDescription() != null) existing.setDescription(data.getDescription());
        if (data.getTargetAvgRating() != null) existing.setTargetAvgRating(data.getTargetAvgRating());
        if (data.getTargetPositiveRate() != null) existing.setTargetPositiveRate(data.getTargetPositiveRate());
        if (data.getDeadline() != null) existing.setDeadline(data.getDeadline());
        if (data.getOwner() != null) existing.setOwner(data.getOwner());
        if (data.getStatus() != null) existing.setStatus(data.getStatus());
        return taskRepository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        taskRepository.deleteById(id);
    }

    public Map<String, Object> getTaskProgress(Long taskId) {
        ReputationTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在"));
        List<Review> approved = reviewRepository.findAll().stream()
                .filter(r -> r.getAttractionId().equals(task.getAttractionId()))
                .filter(r -> "APPROVED".equals(r.getStatus()))
                .collect(java.util.stream.Collectors.toList());

        double avg = approved.isEmpty() ? 0 :
                approved.stream().mapToInt(Review::getRating).average().orElse(0);
        long positive = approved.stream().filter(r -> r.getRating() >= 4).count();
        double positiveRate = approved.isEmpty() ? 0 :
                Math.round((double) positive / approved.size() * 1000) / 10.0;

        long negativeOpen = reviewRepository.findAll().stream()
                .filter(r -> r.getAttractionId().equals(task.getAttractionId()))
                .filter(r -> r.getRating() <= 2)
                .filter(r -> !"CLOSED".equals(r.getHandleStatus()))
                .count();

        boolean overdue = task.getDeadline() != null && task.getDeadline().isBefore(LocalDate.now())
                && !"COMPLETED".equals(task.getStatus());

        Map<String, Object> progress = new HashMap<>();
        progress.put("task", task);
        progress.put("currentAvg", Math.round(avg * 10.0) / 10.0);
        progress.put("currentPositiveRate", positiveRate);
        progress.put("negativeOpen", negativeOpen);
        progress.put("overdue", overdue);
        progress.put("avgReached", task.getTargetAvgRating() != null && avg >= task.getTargetAvgRating());
        progress.put("rateReached", task.getTargetPositiveRate() != null && positiveRate >= task.getTargetPositiveRate());
        return progress;
    }
}
