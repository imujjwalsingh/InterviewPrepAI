package com.interviewprep.interview.session.domain;

import java.util.EnumSet;
import java.util.Set;

/** Interview phases (docs/LLD.md section 4). */
public enum Phase {
    INTRO,
    APPROACH,
    CODING,
    REVIEW,
    COMPLETED,
    ABANDONED;

    public static final Set<Phase> ACTIVE = EnumSet.of(INTRO, APPROACH, CODING, REVIEW);

    public boolean isActive() {
        return ACTIVE.contains(this);
    }

    /** Run is allowed while discussing the approach too (scratch experiments are realistic). */
    public boolean allowsRun() {
        return this == APPROACH || this == CODING || this == REVIEW;
    }

    public boolean allowsSubmit() {
        return this == CODING || this == REVIEW;
    }
}
