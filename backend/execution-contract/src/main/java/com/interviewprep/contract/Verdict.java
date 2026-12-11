package com.interviewprep.contract;

/** Judge verdicts, per test and overall. */
public enum Verdict {
    ACCEPTED,
    WRONG_ANSWER,
    TIME_LIMIT_EXCEEDED,
    MEMORY_LIMIT_EXCEEDED,
    RUNTIME_ERROR,
    COMPILATION_ERROR,
    INTERNAL_ERROR,
    /** Per-test only: not executed because the submission had already failed hard (e.g. a timeout). */
    SKIPPED;

    public boolean isAccepted() {
        return this == ACCEPTED;
    }
}
