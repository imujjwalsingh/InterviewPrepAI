package com.interviewprep.interview.evaluation.domain;

import com.interviewprep.interview.common.persistence.BaseEntity;
import com.interviewprep.interview.evaluation.domain.EvaluationRecords.ScoreEntry;
import com.interviewprep.interview.evaluation.domain.EvaluationRecords.Stats;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** The end-of-interview report. One per session (unique session_id doubles as the "only one generator" lock). */
@Getter
@Entity
@Table(name = "evaluations")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Evaluation extends BaseEntity {

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EvaluationStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "scores_json", columnDefinition = "jsonb")
    private List<ScoreEntry> scores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stats_json", columnDefinition = "jsonb")
    private Stats stats;

    @Column(name = "overall_score", precision = 3, scale = 2)
    private BigDecimal overallScore;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private HireVerdict verdict;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> strengths;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> improvements;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "weak_topics", columnDefinition = "jsonb")
    private List<String> weakTopics;

    @Column(columnDefinition = "text")
    private String summary;

    @Column(name = "generated_by", length = 100)
    private String generatedBy;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Evaluation(UUID sessionId) {
        this.sessionId = sessionId;
        this.status = EvaluationStatus.PENDING;
    }

    public void complete(List<ScoreEntry> scores, Stats stats, BigDecimal overallScore, HireVerdict verdict,
            List<String> strengths, List<String> improvements, List<String> weakTopics, String summary,
            String generatedBy, Instant at) {
        this.scores = scores;
        this.stats = stats;
        this.overallScore = overallScore;
        this.verdict = verdict;
        this.strengths = strengths;
        this.improvements = improvements;
        this.weakTopics = weakTopics;
        this.summary = summary;
        this.generatedBy = generatedBy;
        this.completedAt = at;
        this.status = EvaluationStatus.READY;
    }

    public void fail(Instant at) {
        this.status = EvaluationStatus.FAILED;
        this.completedAt = at;
    }
}
