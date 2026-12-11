package com.interviewprep.interview.submission.domain;

public enum SubmissionType {
    /** Sample tests only. */
    RUN,
    /** All tests, hidden included. */
    SUBMIT,
    /** Admin: the reference solution against all tests. */
    VALIDATION
}
