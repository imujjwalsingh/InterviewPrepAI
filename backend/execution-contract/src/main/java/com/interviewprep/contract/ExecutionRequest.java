package com.interviewprep.contract;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One job for the execution worker. Everything the worker needs travels in the message (including test cases),
 * so the worker never talks to the database: the host that runs untrusted code holds no DB credentials.
 *
 * @param executionId  idempotency key; equals the submission id in interview-service
 * @param sessionId    null for {@link ExecutionPurpose#VALIDATION}
 */
public record ExecutionRequest(
        UUID executionId,
        ExecutionPurpose purpose,
        UUID sessionId,
        UUID problemId,
        Language language,
        String sourceCode,
        int timeLimitMs,
        int memoryLimitMb,
        ComparatorType comparator,
        List<TestCasePayload> testCases,
        Instant requestedAt) {

    public ExecutionRequest {
        testCases = testCases == null ? List.of() : List.copyOf(testCases);
    }
}
