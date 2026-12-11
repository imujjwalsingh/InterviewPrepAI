package com.interviewprep.contract;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Progress/result of one execution, published by the worker on {@link ExecutionTopics#RESULTS}.
 * A RUNNING event has no verdict; a COMPLETED event always has {@code overallVerdict}.
 */
public record ExecutionEvent(
        UUID executionId,
        ExecutionPurpose purpose,
        UUID sessionId,
        ExecutionEventType type,
        Verdict overallVerdict,
        String compileOutput,
        List<TestResultPayload> results,
        String workerId,
        Instant occurredAt) {

    public ExecutionEvent {
        results = results == null ? List.of() : List.copyOf(results);
    }

    public static ExecutionEvent running(ExecutionRequest request, String workerId, Instant now) {
        return new ExecutionEvent(request.executionId(), request.purpose(), request.sessionId(),
                ExecutionEventType.RUNNING, null, null, List.of(), workerId, now);
    }

    public static ExecutionEvent completed(ExecutionRequest request, Verdict overall, String compileOutput,
            List<TestResultPayload> results, String workerId, Instant now) {
        return new ExecutionEvent(request.executionId(), request.purpose(), request.sessionId(),
                ExecutionEventType.COMPLETED, overall, compileOutput, results, workerId, now);
    }
}
