package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import org.springframework.stereotype.Component;

/**
 * 评价质量分独立计算模块。
 *
 * 质量分（0~100）由以下维度加权得出，页面组件不得自行计算：
 *   1. 评分贡献（权重 30）：评分越高得分越高，rating/5 * 30。
 *   2. 正文长度贡献（权重 30）：正文长度在 [20,200] 区间线性得分，<20 字按比例打折，>200 字记满分。
 *   3. 标签贡献（权重 15）：包含至少 1 个标签得满分，否则 0 分（鼓励结构化反馈）。
 *   4. 有用数贡献（权重 25）：每获得 1 个"有用"加 5 分，最高 25 分。
 *
 * 质量分用于驱动管理端"精选候选"排序，设为精选时会被持久化到 review.quality_score。
 */
@Component
public class ReviewQualityCalculator {

    private static final double W_RATING = 30.0;
    private static final double W_LENGTH = 30.0;
    private static final double W_TAG = 15.0;
    private static final double W_HELPFUL = 25.0;

    private static final int LENGTH_MIN = 20;
    private static final int LENGTH_MAX = 200;
    private static final int HELPFUL_CAP = 5;

    public double calculate(Review review) {
        if (review == null) return 0.0;

        double ratingScore = clamp(review.getRating() == null ? 0 : review.getRating(), 1, 5) / 5.0 * W_RATING;

        int len = review.getContent() == null ? 0 : review.getContent().trim().length();
        double lengthScore;
        if (len >= LENGTH_MAX) {
            lengthScore = W_LENGTH;
        } else if (len <= 0) {
            lengthScore = 0;
        } else {
            lengthScore = W_LENGTH * Math.min(1.0, (double) len / LENGTH_MIN);
            if (len > LENGTH_MIN) {
                lengthScore = W_LENGTH * (LENGTH_MIN + (len - LENGTH_MIN)) / (double) LENGTH_MAX;
                lengthScore = Math.min(W_LENGTH, lengthScore);
            }
        }

        boolean hasTags = review.getTags() != null && !review.getTags().isBlank();
        double tagScore = hasTags ? W_TAG : 0.0;

        int helpful = review.getHelpfulCount() == null ? 0 : review.getHelpfulCount();
        double helpfulScore = W_HELPFUL * Math.min(1.0, helpful / (double) HELPFUL_CAP);

        double total = ratingScore + lengthScore + tagScore + helpfulScore;
        return Math.round(Math.min(100.0, total) * 10.0) / 10.0;
    }

    private double clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
