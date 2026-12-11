package com.interviewprep.interview.session.service;

import com.interviewprep.interview.session.domain.Phase;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Which phase changes a candidate (or the interviewer) may make. Ending (→ COMPLETED/ABANDONED) is not a user-chosen
 * transition; it goes through SessionService.end/expire. Pure and table-driven, so it is trivially unit-tested.
 */
public final class PhaseStateMachine {

    private static final Map<Phase, Set<Phase>> ALLOWED = new EnumMap<>(Phase.class);

    static {
        ALLOWED.put(Phase.INTRO, EnumSet.of(Phase.APPROACH, Phase.CODING));
        ALLOWED.put(Phase.APPROACH, EnumSet.of(Phase.CODING));
        ALLOWED.put(Phase.CODING, EnumSet.of(Phase.REVIEW));
        ALLOWED.put(Phase.REVIEW, EnumSet.of(Phase.CODING));
        ALLOWED.put(Phase.COMPLETED, EnumSet.noneOf(Phase.class));
        ALLOWED.put(Phase.ABANDONED, EnumSet.noneOf(Phase.class));
    }

    private PhaseStateMachine() {
    }

    public static boolean canTransition(Phase from, Phase to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static Set<Phase> nextPhases(Phase from) {
        return Set.copyOf(ALLOWED.getOrDefault(from, Set.of()));
    }
}
