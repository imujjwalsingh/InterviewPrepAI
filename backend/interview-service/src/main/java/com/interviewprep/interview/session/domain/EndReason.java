package com.interviewprep.interview.session.domain;

public enum EndReason {
    USER_ENDED,
    TIME_UP,
    ABANDONED,
    /** The user started a new interview while this one was still active. */
    REPLACED
}
