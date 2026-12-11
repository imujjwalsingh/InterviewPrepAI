package com.interviewprep.interview.submission.domain;

import com.interviewprep.contract.Language;
import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One execution request. Its id is the Kafka idempotency key (executionId). Status changes arrive from Kafka and are
 * applied with compare-and-set updates in {@code SubmissionRepository}.
 */
@Getter
@Entity
@Table(name = "submissions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Submission extends BaseEntity {

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private SubmissionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Language language;

    @Column(nullable = false, columnDefinition = "text")
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SubmissionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_verdict", length = 30)
    private Verdict overallVerdict;

    @Column(name = "passed_count")
    private Integer passedCount;

    @Column(name = "total_count")
    private Integer totalCount;

    @Column(name = "compile_output", columnDefinition = "text")
    private String compileOutput;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Submission(UUID sessionId, UUID problemId, UUID userId, SubmissionType type, Language language, String code,
            int totalCount) {
        this.sessionId = sessionId;
        this.problemId = problemId;
        this.userId = userId;
        this.type = type;
        this.language = language;
        this.code = code;
        this.totalCount = totalCount;
        this.status = SubmissionStatus.QUEUED;
        this.attempts = 1;
    }
}
