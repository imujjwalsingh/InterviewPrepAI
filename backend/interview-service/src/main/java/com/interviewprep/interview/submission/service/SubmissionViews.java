package com.interviewprep.interview.submission.service;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.submission.domain.SubmissionStatus;
import com.interviewprep.interview.submission.domain.SubmissionType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API shapes of submissions (docs/LLD.md section 7) plus the event other modules receive when one completes. */
public final class SubmissionViews {

    private SubmissionViews() {
    }

    public record SubmissionView(UUID id, SubmissionType type, SubmissionStatus status, Verdict overallVerdict,
            Integer passedCount, Integer totalCount, String compileOutput, Instant createdAt, Instant completedAt,
            List<TestResultView> results) {
    }

    /** input/expectedOutput/stdout/stderr are null for hidden tests. */
    public record TestResultView(UUID testCaseId, int orderNo, boolean hidden, Verdict verdict, Long runtimeMs,
            Long memoryKb, String input, String expectedOutput, String stdout, String stderr, String message) {
    }

    /** Compact history entry, for the interviewer's context and the evaluation. */
    public record SubmissionRecord(UUID id, SubmissionType type, SubmissionStatus status, Verdict overallVerdict,
            Integer passedCount, Integer totalCount, Instant createdAt) {
    }

    /**
     * Published (Spring event) after a session's Run/Submit result is stored.
     *
     * @param firstFailure the first non-accepted sample/hidden test, or null when everything passed
     */
    public record SubmissionCompleted(UUID sessionId, UUID submissionId, SubmissionType type, SubmissionStatus status,
            Verdict overallVerdict, int passedCount, int totalCount, String compileOutput, FailureInfo firstFailure) {
    }

    /** @param stderrExcerpt only for sample tests (hidden output never leaves the judge) */
    public record FailureInfo(int orderNo, boolean hidden, Verdict verdict, String stderrExcerpt) {
    }
}
