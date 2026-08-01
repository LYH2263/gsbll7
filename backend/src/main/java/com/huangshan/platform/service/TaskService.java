package com.huangshan.platform.service;

import com.huangshan.platform.entity.ImprovementTask;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.repository.ImprovementTaskRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Improvement tasks for low-ranked attractions: track target avg/good-rate and governance closure.
 */
@Service
public class TaskService {

    @Autowired
    private ImprovementTaskRepository improvementTaskRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private NotificationService notificationService;

    public ImprovementTask create(ImprovementTask t) {
        return improvementTaskRepository.save(t);
    }

    public List<ImprovementTask> list() {
        return improvementTaskRepository.findAllByOrderByCreatedAtDesc();
    }

    public ImprovementTask updateStatus(Long id, String status, String note) {
        ImprovementTask t = improvementTaskRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在"));
        if (status != null) {
            t.setStatus(status);
        }
        if (note != null) {
            t.setNote(note);
        }
        return improvementTaskRepository.save(t);
    }

    /**
     * Progress for a task's attraction: current approved avg & good-rate vs target, plus a
     * negative-governance closure summary (rating<=2 closed vs total).
     */
    public Map<String, Object> progress(Long id) {
        ImprovementTask t = improvementTaskRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在"));

        double sum = 0;
        int count = 0;
        int good = 0;
        int negativeTotal = 0;
        int negativeClosed = 0;
        for (Review r : reviewRepository.findAll()) {
            if (t.getAttractionId() == null || !t.getAttractionId().equals(r.getAttractionId())) {
                continue;
            }
            if ("approved".equals(r.getStatus()) && r.getRating() != null) {
                sum += r.getRating();
                count++;
                if (r.getRating() >= 4) {
                    good++;
                }
            }
            if (r.getRating() != null && r.getRating() <= 2) {
                negativeTotal++;
                if ("closed".equals(r.getHandleStatus())) {
                    negativeClosed++;
                }
            }
        }
        double currentAvg = count == 0 ? 0.0 : Math.round(sum / count * 10.0) / 10.0;
        double currentGoodRate = count == 0 ? 0.0 : Math.round(good * 100.0 / count * 10.0) / 10.0;

        double targetAvg = t.getTargetAvg() == null ? 0.0 : t.getTargetAvg();
        double targetGoodRate = t.getTargetGoodRate() == null ? 0.0 : t.getTargetGoodRate();
        boolean reached = currentAvg >= targetAvg && currentGoodRate >= targetGoodRate;

        Map<String, Object> governance = new HashMap<>();
        governance.put("negativeClosed", negativeClosed);
        governance.put("negativeTotal", negativeTotal);

        Map<String, Object> result = new HashMap<>();
        result.put("targetAvg", targetAvg);
        result.put("targetGoodRate", targetGoodRate);
        result.put("currentAvg", currentAvg);
        result.put("currentGoodRate", currentGoodRate);
        result.put("reached", reached);
        result.put("governance", governance);
        return result;
    }

    /**
     * Push an admin notification for each not-done task whose deadline is within 3 days.
     */
    public int checkDueSoon() {
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(3);
        int pushed = 0;
        for (ImprovementTask t : improvementTaskRepository.findAll()) {
            if ("done".equals(t.getStatus())) {
                continue;
            }
            if (t.getDeadline() == null) {
                continue;
            }
            if (!t.getDeadline().isAfter(limit)) {
                notificationService.push("admin", "admin", "task",
                        "整改任务即将到期",
                        "「" + t.getAttractionName() + "」整改任务将于 " + t.getDeadline() + " 到期，请及时跟进。",
                        t.getId());
                pushed++;
            }
        }
        return pushed;
    }
}
