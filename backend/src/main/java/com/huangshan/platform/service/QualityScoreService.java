package com.huangshan.platform.service;

import com.huangshan.platform.entity.Review;
import org.springframework.stereotype.Service;

/**
 * The single source of truth for the review quality score.
 * This module is the ONLY place the formula lives.
 */
@Service
public class QualityScoreService {

    /*
       Quality score (0-100):
          base = rating * 10  (max 50)
          + content length score: min(len/10, 20)  (max 20 for >=200 chars)
          + has tags: +10 if tags non-empty
          + useful votes: min(usefulCount * 2, 15)  (max 15)
          + has official reply: +5
          Hidden reviews score 0. Clamp to [0,100].
     */
    public double calculate(Review r) {
        if (r == null) {
            return 0.0;
        }
        if ("hidden".equals(r.getStatus())) {
            return 0.0;
        }

        double score = 0.0;

        int rating = r.getRating() == null ? 0 : r.getRating();
        score += rating * 10.0; // max 50

        int len = r.getContent() == null ? 0 : r.getContent().length();
        score += Math.min(len / 10.0, 20.0); // max 20

        if (r.getTags() != null && !r.getTags().isEmpty()) {
            score += 10.0;
        }

        int useful = r.getUsefulCount() == null ? 0 : r.getUsefulCount();
        score += Math.min(useful * 2.0, 15.0); // max 15

        if (r.getOfficialReply() != null && !r.getOfficialReply().isEmpty()) {
            score += 5.0;
        }

        if (score < 0.0) {
            score = 0.0;
        }
        if (score > 100.0) {
            score = 100.0;
        }
        return score;
    }
}
