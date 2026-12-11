package com.interviewprep.interview.evaluation.domain;

import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Spaced-repetition state for one (user, topic). A struggle resets the streak and schedules a review tomorrow; each
 * success pushes the next review further out (1, 3, 7, 14, 30 days).
 */
@Getter
@Entity
@Table(name = "topic_mastery")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TopicMastery extends BaseEntity {

    static final int[] INTERVAL_DAYS = {1, 3, 7, 14, 30};

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 50)
    private String topic;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private int struggles;

    @Column(nullable = false)
    private int streak;

    @Column(name = "mastery_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal masteryScore;

    @Column(name = "last_practiced_at")
    private Instant lastPracticedAt;

    @Column(name = "next_review_at")
    private Instant nextReviewAt;

    public TopicMastery(UUID userId, String topic) {
        this.userId = userId;
        this.topic = topic;
        this.masteryScore = BigDecimal.ZERO;
    }

    /** @param sessionScore 0..100 for this attempt */
    public void recordAttempt(boolean struggled, double sessionScore, Instant now) {
        attempts++;
        if (struggled) {
            struggles++;
            streak = 0;
        } else {
            streak++;
        }
        int days = struggled ? 1 : INTERVAL_DAYS[Math.min(streak - 1, INTERVAL_DAYS.length - 1)];
        double blended = attempts == 1 ? sessionScore : 0.6 * masteryScore.doubleValue() + 0.4 * sessionScore;
        masteryScore = BigDecimal.valueOf(blended).setScale(2, RoundingMode.HALF_UP);
        lastPracticedAt = now;
        nextReviewAt = now.plus(Duration.ofDays(days));
    }
}
