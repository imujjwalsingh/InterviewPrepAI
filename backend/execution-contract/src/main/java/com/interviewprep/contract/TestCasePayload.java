package com.interviewprep.contract;

import java.util.UUID;

/**
 * One test inside an {@link ExecutionRequest}.
 *
 * @param hidden hidden tests never get their stdout/stderr echoed back, so their data can't leak to the browser
 */
public record TestCasePayload(UUID testCaseId, int orderNo, String input, String expectedOutput, boolean hidden) {
}
