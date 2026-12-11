package com.interviewprep.interview.session.domain;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.persistence.BaseEntity;
import com.interviewprep.interview.problem.domain.Difficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One interview. Hot, concurrently-updated fields (phase, counters, warning flags) are changed with targeted
 * compare-and-set UPDATE statements in {@code CodingSessionRepository}, not by load-modify-save, so a timer tick, a
 * hint request and a Kafka result can't overwrite each other's changes.
 */
@Getter
@Entity
@Table(name = "coding_sessions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CodingSession extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Language language;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Difficulty difficulty;

    @Column(name = "requested_topic", length = 50)
    private String requestedTopic;

    @Column(name = "target_company", length = 100)
    private String targetCompany;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Phase phase;

    @Column(name = "phase_changed_at", nullable = false)
    private Instant phaseChangedAt;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "end_reason", length = 20)
    private EndReason endReason;

    @Column(name = "duration_limit_min", nullable = false)
    private int durationLimitMin;

    @Column(name = "hints_used", nullable = false)
    private int hintsUsed;

    @Column(name = "max_hint_level", nullable = false)
    private int maxHintLevel;

    @Column(name = "run_count", nullable = false)
    private int runCount;

    @Column(name = "submit_count", nullable = false)
    private int submitCount;

    @Column(name = "approach_summary", columnDefinition = "text")
    private String approachSummary;

    @Column(name = "conversation_summary", columnDefinition = "text")
    private String conversationSummary;

    @Column(name = "summarized_message_count", nullable = false)
    private int summarizedMessageCount;

    @Column(name = "latest_code", columnDefinition = "text")
    private String latestCode;

    @Column(name = "warned_15", nullable = false)
    private boolean warned15;

    @Column(name = "warned_5", nullable = false)
    private boolean warned5;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_status", nullable = false, length = 20)
    private EvaluationStatus evaluationStatus;

    @Column(name = "final_verdict", length = 20)
    private String finalVerdict;

    public CodingSession(UUID userId, UUID problemId, Language language, Difficulty difficulty, String requestedTopic,
            String targetCompany, Instant now, int durationLimitMin) {
        this.userId = userId;
        this.problemId = problemId;
        this.language = language;
        this.difficulty = difficulty;
        this.requestedTopic = requestedTopic;
        this.targetCompany = targetCompany;
        this.phase = Phase.INTRO;
        this.phaseChangedAt = now;
        this.startedAt = now;
        this.durationLimitMin = durationLimitMin;
        this.endsAt = now.plus(Duration.ofMinutes(durationLimitMin));
        this.evaluationStatus = EvaluationStatus.NONE;
    }

    public long minutesLeft(Instant now) {
        return Math.max(0, Duration.between(now, endsAt).toMinutes());
    }

    public long minutesElapsed(Instant now) {
        Instant end = endedAt != null ? endedAt : now;
        return Math.max(0, Duration.between(startedAt, end).toMinutes());
    }
}
