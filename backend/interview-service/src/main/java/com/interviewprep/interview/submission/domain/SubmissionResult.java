package com.interviewprep.interview.submission.domain;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Verdict of one test. stdout/stderr are stored for sample tests only (the worker never sends them for hidden ones). */
@Getter
@Entity
@Table(name = "submission_results")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubmissionResult extends BaseEntity {

    @Column(name = "submission_id", nullable = false)
    private UUID submissionId;

    @Column(name = "test_case_id", nullable = false)
    private UUID testCaseId;

    @Column(name = "order_no", nullable = false)
    private int orderNo;

    @Column(name = "is_hidden", nullable = false)
    private boolean hidden;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Verdict verdict;

    @Column(name = "runtime_ms")
    private Long runtimeMs;

    @Column(name = "memory_kb")
    private Long memoryKb;

    @Column(columnDefinition = "text")
    private String stdout;

    @Column(columnDefinition = "text")
    private String stderr;

    @Column(length = 500)
    private String message;

    public SubmissionResult(UUID submissionId, UUID testCaseId, int orderNo, boolean hidden, Verdict verdict,
            Long runtimeMs, Long memoryKb, String stdout, String stderr, String message) {
        this.submissionId = submissionId;
        this.testCaseId = testCaseId;
        this.orderNo = orderNo;
        this.hidden = hidden;
        this.verdict = verdict;
        this.runtimeMs = runtimeMs;
        this.memoryKb = memoryKb;
        // Defence in depth: even if a worker misbehaved, hidden-test output is never stored.
        this.stdout = hidden ? null : stdout;
        this.stderr = hidden ? null : stderr;
        this.message = hidden ? null : truncate(message, 500);
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
