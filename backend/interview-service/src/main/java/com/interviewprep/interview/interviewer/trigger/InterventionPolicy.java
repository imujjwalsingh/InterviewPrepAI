package com.interviewprep.interview.interviewer.trigger;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.submission.domain.SubmissionType;
import java.time.Duration;
import java.time.Instant;

/**
 * When should the interviewer speak up unprompted? Real interviewers don't interrupt constantly, so: only on clear
 * signals (idle too long, repeated identical failures, a flagged wrong direction), and never twice within the cooldown.
 * Pure functions over {@link TriggerState}: no Spring, no clock, fully unit-tested.
 */
public final class InterventionPolicy {

    private final Settings settings;

    public InterventionPolicy(Settings settings) {
        this.settings = settings;
    }

    /**
     * @param idleAfter           silence before an idle nudge
     * @param cooldown            minimum gap between unsolicited messages
     * @param failureStreak       identical failures in a row before offering debugging help
     * @param directionInterval   minimum gap between LLM direction checks (cost control)
     * @param directionMinNewLines code growth needed before another direction check
     */
    public record Settings(Duration idleAfter, Duration cooldown, int failureStreak, Duration directionInterval,
            int directionMinNewLines) {
    }

    public boolean cooldownOver(TriggerState state, Instant now) {
        return state.lastInterventionAt() == null
                || !now.isBefore(state.lastInterventionAt().plus(settings.cooldown()));
    }

    /** A new snapshot: record progress if the normalised code changed. */
    public TriggerState onSnapshot(TriggerState state, String normalizedHash, int lines, Instant now) {
        if (normalizedHash.equals(state.lastCodeHash())) {
            return state;
        }
        return state.withProgress(now, normalizedHash, lines);
    }

    /**
     * Should the code be checked against the stated approach now? Only while coding, when there is an approach to
     * compare with, the code has grown meaningfully since the last check, and enough time has passed.
     */
    public boolean directionCheckDue(TriggerState state, Phase phase, boolean hasApproach, Instant now) {
        if (phase != Phase.CODING || !hasApproach || !cooldownOver(state, now)) {
            return false;
        }
        boolean grown = state.codeLines() - state.linesAtDirectionCheck() >= settings.directionMinNewLines();
        boolean intervalOver = state.lastDirectionCheckAt() == null
                || !now.isBefore(state.lastDirectionCheckAt().plus(settings.directionInterval()));
        return grown && intervalOver;
    }

    /**
     * Folds a Run/Submit result into the failure streak.
     *
     * @return the new state and whether the interviewer should offer debugging help now
     */
    public SubmissionOutcome onSubmission(TriggerState state, SubmissionType type, Verdict verdict, Instant now) {
        if (verdict == null || verdict == Verdict.ACCEPTED || verdict == Verdict.INTERNAL_ERROR) {
            // Accepted resets the streak; infrastructure errors are not the candidate's failures.
            TriggerState next = verdict == Verdict.INTERNAL_ERROR ? state : state.withFailures(0, null);
            return new SubmissionOutcome(next, false);
        }
        int streak = verdict.name().equals(state.failureVerdict()) ? state.failureStreak() + 1 : 1;
        TriggerState next = state.withFailures(streak, verdict.name());
        if (streak >= settings.failureStreak() && cooldownOver(state, now)) {
            // Reset so the same streak doesn't trigger again on the very next failure.
            return new SubmissionOutcome(next.withFailures(0, verdict.name()), true);
        }
        return new SubmissionOutcome(next, false);
    }

    /** No meaningful code change for {@code idleAfter} while coding (measured from the latest of progress, phase start
     * and the last nudge, so a silent candidate is nudged at most once per idle period). */
    public boolean idleNudgeDue(TriggerState state, Phase phase, Instant phaseChangedAt, Instant now) {
        if (phase != Phase.CODING || !cooldownOver(state, now)) {
            return false;
        }
        Instant reference = latest(phaseChangedAt, state.lastProgressAt(), state.lastInterventionAt());
        return !now.isBefore(reference.plus(settings.idleAfter()));
    }

    public long idleMinutes(TriggerState state, Instant phaseChangedAt, Instant now) {
        return Duration.between(latest(phaseChangedAt, state.lastProgressAt(), null), now).toMinutes();
    }

    private static Instant latest(Instant a, Instant b, Instant c) {
        Instant max = a;
        if (b != null && b.isAfter(max)) {
            max = b;
        }
        if (c != null && c.isAfter(max)) {
            max = c;
        }
        return max;
    }

    public record SubmissionOutcome(TriggerState state, boolean intervene) {
    }
}
