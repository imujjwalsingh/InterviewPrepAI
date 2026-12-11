package com.interviewprep.interview.submission.domain;

/** QUEUED → RUNNING → DONE, or FAILED (infrastructure problem / stuck); FAILED can be retried. */
public enum SubmissionStatus {
    QUEUED,
    RUNNING,
    DONE,
    FAILED;

    public boolean inFlight() {
        return this == QUEUED || this == RUNNING;
    }
}
