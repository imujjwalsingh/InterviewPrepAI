package com.interviewprep.contract;

import java.util.UUID;

/**
 * Verdict of one test. {@code stdout}/{@code stderr} are only filled for sample (non-hidden) tests and are truncated.
 *
 * @param message short human-readable detail, e.g. "Output limit exceeded"; never contains hidden test data
 */
public record TestResultPayload(
        UUID testCaseId,
        int orderNo,
        boolean hidden,
        Verdict verdict,
        Long runtimeMs,
        Long memoryKb,
        String stdout,
        String stderr,
        String message) {
}
