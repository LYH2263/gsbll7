package com.huangshan.platform.config;

import com.huangshan.platform.entity.*;
import com.huangshan.platform.repository.*;
import com.huangshan.platform.service.ReviewQualityCalculator;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Configuration
public class DataSeeder {

    private static final String[][] ATTRACTIONS = {
            {"1", "迎客松", "https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?w=400&q=80"},
            {"2", "西海大峡谷", "https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=400&q=80"},
            {"3", "光明顶", "https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?w=400&q=80"},
            {"4", "宏村", "https://images.unsplash.com/photo-1599571234909-29ed5d1321d6?w=400&q=80"},
            {"5", "莲花峰", "https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?w=400&q=80"}
    };

    private static final String[] USERS = {"traveler01", "hiker_pro", "mountain_lover", "photo_zhao", "weekend_qian", "sun_li"};
    private static final String[] REVIEW_CONTENTS = {
            "奇松怪石名不虚传，空气清新，工作人员很热情。",
            "云海日出太震撼了，值得早起等候！",
            "索道排队时间较长，但整体票价还算合理。",
            "山上餐饮价格偏高，味道一般，建议自备干粮。",
            "酒店服务周到，房间干净，看日出位置极佳。",
            "风景一流，但山路陡峭，老人小孩需谨慎。",
            "免费景点，风景超值，强烈推荐。",
            "导览图不清晰，咨询台态度很差，体验很不好。垃圾",
            "排队两小时吃饭，上菜还上错了，非常失望，简直是骗子。",
            "缆车风景绝美，就是旺季人太多了。"
    };
    private static final List<String> TAG_LIST = List.of("风景", "交通", "餐饮", "服务", "住宿", "性价比");

    @Bean
    CommandLineRunner seedData(ReviewRepository reviewRepository,
                               ReviewReportRepository reportRepository,
                               ReplyTemplateRepository templateRepository,
                               SensitiveWordRepository sensitiveWordRepository,
                               HelpfulVoteRepository helpfulVoteRepository,
                               ReviewTaskRepository taskRepository,
                               NotificationRepository notificationRepository,
                               PointRecordRepository pointRecordRepository,
                               ReviewQualityCalculator qualityCalculator) {
        return args -> {
            if (sensitiveWordRepository.count() == 0) {
                for (String w : List.of("垃圾", "骗子", "脏话示例", "差评托")) {
                    SensitiveWord sw = new SensitiveWord();
                    sw.setWord(w);
                    sensitiveWordRepository.save(sw);
                }
            }

            if (templateRepository.count() == 0) {
                for (String[] t : new String[][]{
                        {"感谢好评", "亲爱的游客，非常感谢您对黄山景区的认可与好评！我们将继续努力，为您提供更优质的游览体验。", "好评回复"},
                        {"致歉与改进", "非常抱歉给您带来了不佳的体验。我们已将您反馈的问题记录并转交相关部门整改，欢迎您随时通过客服与我们联系。", "差评回复"},
                        {"通用感谢", "感谢您的宝贵评价，您的建议是我们持续进步的动力。黄山旅游平台竭诚为您服务！", "通用"}
                }) {
                    ReplyTemplate tmpl = new ReplyTemplate();
                    tmpl.setTitle(t[0]);
                    tmpl.setContent(t[1]);
                    tmpl.setCategory(t[2]);
                    templateRepository.save(tmpl);
                }
            }

            if (reviewRepository.count() > 0) return;

            Random random = new Random(42);
            LocalDateTime now = LocalDateTime.now();
            List<Review> saved = new ArrayList<>();

            for (int dayOffset = 35; dayOffset >= 0; dayOffset--) {
                int perDay = 2 + random.nextInt(4);
                for (int n = 0; n < perDay; n++) {
                    String[] attraction = ATTRACTIONS[random.nextInt(ATTRACTIONS.length)];
                    String content = REVIEW_CONTENTS[random.nextInt(REVIEW_CONTENTS.length)];
                    String tags;
                    int rating;
                    boolean sensitiveHit = false;
                    String matchedWords = null;

                    if (random.nextInt(100) < 20) {
                        rating = 1 + random.nextInt(2);
                        tags = joinTags(List.of(TAG_LIST.get(random.nextInt(TAG_LIST.size()))));
                        if (content.contains("垃圾")) { sensitiveHit = true; matchedWords = "垃圾"; }
                        if (content.contains("骗子")) { sensitiveHit = true; matchedWords = "骗子"; }
                    } else {
                        rating = 4 + random.nextInt(2);
                        int tagCount = 1 + random.nextInt(2);
                        List<String> shuffled = new ArrayList<>(TAG_LIST);
                        Collections.shuffle(shuffled, random);
                        tags = joinTags(shuffled.subList(0, tagCount));
                    }

                    Review r = new Review();
                    r.setAttractionId(Long.valueOf(attraction[0]));
                    r.setAttractionName(attraction[1]);
                    r.setAttractionImage(attraction[2]);
                    r.setUsername(USERS[random.nextInt(USERS.length)]);
                    r.setRating(rating);
                    r.setContent(content);
                    r.setTags(tags);
                    r.setSensitiveHit(sensitiveHit);
                    r.setMatchedWords(matchedWords);
                    r.setHelpfulCount(0);
                    r.setPointsAwarded(false);
                    r.setFeatured(false);
                    r.setCreatedAt(now.minusDays(dayOffset).minusHours(random.nextInt(12)).minusMinutes(random.nextInt(60)));
                    r.setUpdatedAt(r.getCreatedAt());

                    if (sensitiveHit) {
                        r.setStatus(random.nextBoolean() ? "PENDING" : "HIDDEN");
                    } else {
                        r.setStatus("APPROVED");
                    }
                    if (rating <= 2) {
                        int cs = random.nextInt(3);
                        r.setClosureStatus(cs == 0 ? "PENDING" : cs == 1 ? "PROCESSING" : "CLOSED");
                        if ("PROCESSING".equals(r.getClosureStatus()) || "CLOSED".equals(r.getClosureStatus())) {
                            r.setAssignee("客服" + (1 + random.nextInt(3)) + "号");
                        }
                        if ("CLOSED".equals(r.getClosureStatus())) {
                            r.setClosureRemark("已联系游客致歉并补偿优惠券，游客表示接受。");
                            r.setClosedAt(r.getCreatedAt().plusDays(1));
                        }
                    }
                    reviewRepository.save(r);
                    saved.add(r);

                    if ("APPROVED".equals(r.getStatus())) {
                        PointRecord pr = new PointRecord();
                        pr.setUsername(r.getUsername());
                        pr.setPoints(20);
                        pr.setSource("APPROVED");
                        pr.setReviewId(r.getId());
                        pr.setRemark("评价通过奖励");
                        pointRecordRepository.save(pr);
                        r.setPointsAwarded(true);
                        reviewRepository.save(r);
                    }

                    if (rating <= 2 && random.nextBoolean()) {
                        ReviewReport report = new ReviewReport();
                        report.setReviewId(r.getId());
                        report.setReporter(USERS[random.nextInt(USERS.length)]);
                        report.setReason("评价内容不当/疑似恶意差评");
                        report.setStatus(random.nextBoolean() ? "PENDING" : (random.nextBoolean() ? "HIDDEN" : "REJECTED"));
                        report.setCreatedAt(r.getCreatedAt().plusHours(2));
                        reportRepository.save(report);
                    }
                }
            }

            for (Review r : saved) {
                if (!"APPROVED".equals(r.getStatus())) continue;
                int votes = random.nextInt(8);
                for (int v = 0; v < votes; v++) {
                    String voter = USERS[random.nextInt(USERS.length)];
                    if (voter.equals(r.getUsername())) continue;
                    if (helpfulVoteRepository.existsByReviewIdAndUsername(r.getId(), voter)) continue;
                    HelpfulVote vote = new HelpfulVote();
                    vote.setReviewId(r.getId());
                    vote.setUsername(voter);
                    helpfulVoteRepository.save(vote);
                }
                r.setHelpfulCount((int) helpfulVoteRepository.countByReviewId(r.getId()));
            }

            List<Review> approved = saved.stream().filter(r -> "APPROVED".equals(r.getStatus())).toList();
            for (Review r : approved) {
                r.setQualityScore(qualityCalculator.calculate(r));
            }
            List<Review> byQuality = approved.stream()
                    .sorted(Comparator.comparingDouble(Review::getQualityScore).reversed())
                    .toList();
            for (int i = 0; i < Math.min(6, byQuality.size()); i++) {
                Review r = byQuality.get(i);
                r.setFeatured(true);
                r.setFeatureWeight(100 - i * 10);
                r.setFeaturePosition(i % 2 == 0 ? "BOTH" : "DETAIL");
                r.setFeaturedAt(now.minusDays(random.nextInt(5)));
                PointRecord pr = new PointRecord();
                pr.setUsername(r.getUsername());
                pr.setPoints(30);
                pr.setSource("FEATURED");
                pr.setReviewId(r.getId());
                pr.setRemark("评价入选精选奖励");
                pointRecordRepository.save(pr);
                notificationRepository.save(buildNotification(r.getUsername(), "FEATURED",
                        "您的评价被设为精选",
                        "您对「" + r.getAttractionName() + "」的评价已入选精选，奖励 30 积分！", r.getId()));
            }
            reviewRepository.saveAll(approved);

            ReviewTask task = new ReviewTask();
            task.setAttractionId(2L);
            task.setAttractionName("西海大峡谷");
            task.setTitle("提升西海大峡谷服务口碑");
            task.setDescription("近期差评集中在排队与交通，需加强引导与索道运力。");
            task.setTargetAvg(4.5);
            task.setTargetGoodRate(90.0);
            task.setDueDate(LocalDate.now().plusDays(10));
            task.setAssignee("客服1号");
            task.setStatus("IN_PROGRESS");
            taskRepository.save(task);

            ReviewTask task2 = new ReviewTask();
            task2.setAttractionId(4L);
            task2.setAttractionName("宏村");
            task2.setTitle("改善宏村餐饮评价");
            task2.setDescription("针对餐饮价格与口味问题进行整改。");
            task2.setTargetAvg(4.3);
            task2.setTargetGoodRate(85.0);
            task2.setDueDate(LocalDate.now().plusDays(20));
            task2.setAssignee("客服2号");
            task2.setStatus("IN_PROGRESS");
            taskRepository.save(task2);

            Review first = approved.isEmpty() ? null : approved.get(0);
            if (first != null) {
                notificationRepository.save(buildNotification(first.getUsername(), "REPLY",
                        "您的评价收到官方回复",
                        "您对「" + first.getAttractionName() + "」的评价有新的官方回复。", first.getId()));
            }
        };
    }

    private Notification buildNotification(String recipient, String type, String title, String content, Long refId) {
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setRefId(refId);
        n.setRead(false);
        return n;
    }

    private String joinTags(List<String> tags) {
        return String.join(",", tags);
    }
}
