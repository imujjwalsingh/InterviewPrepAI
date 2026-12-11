package com.interviewprep.contract;

/** Why the code is being executed. Decides which tests run and how results are routed. */
public enum ExecutionPurpose {
    /** Candidate pressed Run: sample tests only. */
    RUN,
    /** Candidate pressed Submit: all tests including hidden ones. */
    SUBMIT,
    /** Admin validates a problem: reference solution against all tests. */
    VALIDATION
}
