package com.huangshan.platform.service;

import com.huangshan.platform.entity.ImprovementTask;
import com.huangshan.platform.entity.Notification;
import com.huangshan.platform.entity.PointRecord;
import com.huangshan.platform.entity.Review;
import com.huangshan.platform.entity.ReviewReport;
import com.huangshan.platform.repository.ImprovementTaskRepository;
import com.huangshan.platform.repository.NotificationRepository;
import com.huangshan.platform.repository.PointRecordRepository;
import com.huangshan.platform.repository.ReviewReportRepository;
import com.huangshan.platform.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Seeds demo review/report data for the analytics subsystem. Only runs when the reviews table
 * is empty so it never duplicates. createdAt/status are set explicitly so historical dates and
 * moderation states stick (the @PrePersist guard only fills nulls).
 */
@Service
public class SeedService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewReportRepository reviewReportRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PointRecordRepository pointRecordRepository;

    @Autowired
    private ImprovementTaskRepository improvementTaskRepository;

    @Autowired
    private QualityScoreService qualityScoreService;

    private static final Long[] ATTR_IDS = {1L, 2L, 3L, 4L, 5L};
    private static final String[] ATTR_NAMES = {"迎客松", "西海大峡谷", "光明顶", "宏村", "莲花峰"};
    private static final String[] TAG_SETS = {
            "风景", "风景,交通", "风景,餐饮", "服务", "交通,服务",
            "风景,服务", "餐饮,服务", "风景,交通,餐饮", "风景,交通,餐饮,服务", "交通"
    };
    private static final String[] USERNAMES = {
            "张三", "李四", "王五", "赵六", "钱七", "孙八", "周九", "吴十", "游客A", "游客B"
    };

    public Map<String, Object> seedDemoData() {
        Map<String, Object> summary = new HashMap<>();
        if (reviewRepository.count() > 0) {
            summary.put("reviews", 0);
            summary.put("reports", 0);
            summary.put("message", "已存在评价数据，跳过生成");
            return summary;
        }

        LocalDateTime now = LocalDateTime.now();
        List<Review> created = new ArrayList<>();

        // Deterministic pseudo spread over the last ~35 days, 36 reviews
        int total = 36;
        for (int i = 0; i < total; i++) {
            int attrIdx = i % 5;
            int rating = 1 + (i * 7 + 3) % 5; // 1..5 varied
            long daysAgo = i % 35;             // spread across last 35 days
            int hour = 8 + (i % 12);

            Review r = new Review();
            r.setUserId((long) (i % 8 + 1));
            r.setUsername(USERNAMES[i % USERNAMES.length]);
            r.setAttractionId(ATTR_IDS[attrIdx]);
            r.setAttractionName(ATTR_NAMES[attrIdx]);
            r.setRating(rating);
            r.setTags(TAG_SETS[i % TAG_SETS.length]);
            r.setOrderId("ORD" + (10000 + i));
            r.setCreatedAt(now.minusDays(daysAgo).withHour(hour).withMinute(0).withSecond(0).withNano(0));

            String status = "approved";
            String content;
            if (i % 11 == 4) {
                // sensitive-word review -> pending
                status = "pending";
                content = "这个地方体验很差，简直是垃圾，管理需要改进。";
            } else if (i % 13 == 7) {
                // advertising sensitive word -> pending
                status = "pending";
                content = "顺便发个广告，加我微信有优惠票。";
            } else if (i % 9 == 8) {
                status = "hidden";
                content = "内容包含不当信息，已隐藏处理。";
            } else if (rating >= 4) {
                content = "风景非常壮观，服务也很到位，值得再来一次！";
            } else if (rating <= 2) {
                content = "排队时间太长，交通不太方便，体验一般。";
            } else {
                content = "整体还可以，中规中矩，适合周末出行。";
            }
            r.setStatus(status);
            r.setContent(content);

            // Official reply on some approved reviews
            if ("approved".equals(status) && i % 5 == 0) {
                r.setOfficialReply("感谢您的反馈，欢迎再次光临黄山！");
                r.setReplyTime(r.getCreatedAt().plusDays(1));
            }

            // Negative governance for low ratings (rating<=2), varied handleStatus
            if (rating <= 2 && !"hidden".equals(status)) {
                int mod = i % 3;
                if (mod == 0) {
                    r.setHandleStatus("pending");
                } else if (mod == 1) {
                    r.setHandler("运营小组");
                    r.setHandleStatus("processing");
                    r.setHandleNote("已联系游客了解具体情况。");
                    r.setHandleTime(r.getCreatedAt().plusHours(5));
                } else {
                    r.setHandler("客服中心");
                    r.setHandleStatus("closed");
                    r.setHandleNote("已补偿并致歉，问题闭环。");
                    r.setHandleTime(r.getCreatedAt().plusDays(1));
                }
            }

            created.add(reviewRepository.save(r));
        }

        // A handful of report rows referencing some reviews
        int reportCount = 0;
        int[] reportTargets = {0, 5, 8, 12, 18, 24};
        String[] reportStatuses = {"pending", "pending", "rejected", "hidden", "pending", "rejected"};
        String[] reasons = {"内容不实", "涉嫌广告", "人身攻击", "含敏感词", "重复刷评", "违规内容"};
        for (int k = 0; k < reportTargets.length; k++) {
            int idx = reportTargets[k];
            if (idx >= created.size()) {
                continue;
            }
            Review target = created.get(idx);
            ReviewReport rep = new ReviewReport();
            rep.setReviewId(target.getId());
            rep.setReporterId("reporter" + (k + 1));
            rep.setReason(reasons[k % reasons.length]);
            rep.setStatus(reportStatuses[k % reportStatuses.length]);
            rep.setCreatedAt(target.getCreatedAt() == null ? now : target.getCreatedAt().plusHours(2));
            if (!"pending".equals(rep.getStatus())) {
                rep.setHandleTime(rep.getCreatedAt().plusHours(6));
            }
            reviewReportRepository.save(rep);
            reportCount++;
        }

        summary.put("reviews", created.size());
        summary.put("reports", reportCount);

        // ---- Word-of-mouth distribution & incentive demo data ----
        // Mark ~5 approved high-rating reviews as featured. featured lists are approved-only.
        int featuredCount = 0;
        if (reviewRepository.count() > 0) {
            String[] slots = {"detail", "home", "both", "detail", "home"};
            int[] weights = {100, 90, 80, 70, 60};
            int[] usefuls = {12, 8, 20, 5, 15};
            int marked = 0;
            for (Review r : created) {
                if (marked >= 5) {
                    break;
                }
                if ("approved".equals(r.getStatus()) && r.getRating() != null && r.getRating() >= 4) {
                    r.setFeatured(true);
                    r.setFeaturedWeight(weights[marked]);
                    r.setFeaturedSlot(slots[marked]);
                    r.setUsefulCount(usefuls[marked]);
                    r.setQualityScore(qualityScoreService.calculate(r));
                    reviewRepository.save(r);
                    marked++;
                }
            }
            featuredCount = marked;
        }
        summary.put("featured", featuredCount);

        // ~4 point records (only when empty)
        int pointCount = 0;
        if (pointRecordRepository.count() == 0) {
            int marked = 0;
            List<Object[]> awards = new ArrayList<>();
            for (Review r : created) {
                if (marked >= 2) {
                    break;
                }
                if ("approved".equals(r.getStatus()) && r.getRating() != null && r.getRating() >= 4) {
                    awards.add(new Object[]{r.getUsername(), 10, "review_approved", r.getId()});
                    awards.add(new Object[]{r.getUsername(), 20, "review_featured", r.getId()});
                    marked++;
                }
            }
            for (Object[] a : awards) {
                PointRecord pr = new PointRecord();
                pr.setUsername((String) a[0]);
                pr.setPoints((Integer) a[1]);
                pr.setReason((String) a[2]);
                pr.setReviewId((Long) a[3]);
                pointRecordRepository.save(pr);
                pointCount++;
            }
        }
        summary.put("points", pointCount);

        // ~2 improvement tasks for the lowest-ranked attractions (only when empty)
        int taskCount = 0;
        if (improvementTaskRepository.count() == 0) {
            ImprovementTask t1 = new ImprovementTask();
            t1.setAttractionId(4L);
            t1.setAttractionName("宏村");
            t1.setTargetAvg(4.2);
            t1.setTargetGoodRate(80.0);
            t1.setOwner("运营小组");
            t1.setDeadline(LocalDate.now().plusDays(2));
            t1.setStatus("doing");
            t1.setNote("针对交通与排队问题制定整改计划。");
            improvementTaskRepository.save(t1);
            taskCount++;

            ImprovementTask t2 = new ImprovementTask();
            t2.setAttractionId(5L);
            t2.setAttractionName("莲花峰");
            t2.setTargetAvg(4.0);
            t2.setTargetGoodRate(75.0);
            t2.setOwner("客服中心");
            t2.setDeadline(LocalDate.now().plusDays(10));
            t2.setStatus("open");
            t2.setNote("提升餐饮与服务体验。");
            improvementTaskRepository.save(t2);
            taskCount++;
        }
        summary.put("tasks", taskCount);

        // ~4 notifications (mix user/admin, read/unread) (only when empty)
        int notificationCount = 0;
        if (notificationRepository.count() == 0) {
            Notification n1 = new Notification();
            n1.setRecipient("张三");
            n1.setRole("user");
            n1.setType("featured");
            n1.setTitle("您的评价被设为精选");
            n1.setContent("恭喜，您的评价已被设为精选，将在口碑展示区展示。");
            n1.setRelatedId(created.isEmpty() ? null : created.get(0).getId());
            n1.setRead(false);
            notificationRepository.save(n1);
            notificationCount++;

            Notification n2 = new Notification();
            n2.setRecipient("李四");
            n2.setRole("user");
            n2.setType("reply");
            n2.setTitle("官方已回复您的评价");
            n2.setContent("感谢您的反馈，欢迎再次光临黄山！");
            n2.setRelatedId(created.size() > 1 ? created.get(1).getId() : null);
            n2.setRead(true);
            notificationRepository.save(n2);
            notificationCount++;

            Notification n3 = new Notification();
            n3.setRecipient("admin");
            n3.setRole("admin");
            n3.setType("report");
            n3.setTitle("有新的评价举报待处理");
            n3.setContent("收到一条评价举报，请及时审核处理。");
            n3.setRelatedId(created.isEmpty() ? null : created.get(0).getId());
            n3.setRead(false);
            notificationRepository.save(n3);
            notificationCount++;

            Notification n4 = new Notification();
            n4.setRecipient("admin");
            n4.setRole("admin");
            n4.setType("task");
            n4.setTitle("整改任务即将到期");
            n4.setContent("「宏村」整改任务即将到期，请及时跟进。");
            n4.setRelatedId(null);
            n4.setRead(false);
            notificationRepository.save(n4);
            notificationCount++;
        }
        summary.put("notifications", notificationCount);

        return summary;
    }
}
