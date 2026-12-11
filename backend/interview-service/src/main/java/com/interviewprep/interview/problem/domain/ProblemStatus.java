package com.interviewprep.interview.problem.domain;

/** Only PUBLISHED problems are given to candidates; ARCHIVED replaces deletion so past sessions stay intact. */
public enum ProblemStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED
}
