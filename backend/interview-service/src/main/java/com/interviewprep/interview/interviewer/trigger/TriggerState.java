package com.interviewprep.interview.interviewer.trigger;

import java.time.Instant;

/**
 * What the interviewer remembers between events to decide whether to speak up. Lives in Redis (high-churn, ephemeral,
 * TTL-bound), not in Postgres.
 *
 * @param lastProgressAt        last time the normalised code changed
 * @param lastCodeHash          hash of the normalised code (comments/whitespace removed)
 * @param codeLines             non-blank lines in the latest code
 * @param failureStreak         consecutive failed runs with the same verdict
 * @param failureVerdict        that verdict
 * @param lastInterventionAt    last unsolicited interviewer message (cooldown)
 * @param lastDirectionCheckAt  last LLM direction check
 * @param linesAtDirectionCheck code size at that check
 */
public record TriggerState(Instant lastProgressAt, String lastCodeHash, int codeLines, int failureStreak,
        String failureVerdict, Instant lastInterventionAt, Instant lastDirectionCheckAt, int linesAtDirectionCheck) {

    public static TriggerState initial() {
        return new TriggerState(null, null, 0, 0, null, null, null, 0);
    }

    public TriggerState withProgress(Instant at, String hash, int lines) {
        return new TriggerState(at, hash, lines, failureStreak, failureVerdict, lastInterventionAt, lastDirectionCheckAt,
                linesAtDirectionCheck);
    }

    public TriggerState withFailures(int streak, String verdict) {
        return new TriggerState(lastProgressAt, lastCodeHash, codeLines, streak, verdict, lastInterventionAt,
                lastDirectionCheckAt, linesAtDirectionCheck);
    }

    public TriggerState withIntervention(Instant at) {
        return new TriggerState(lastProgressAt, lastCodeHash, codeLines, failureStreak, failureVerdict, at,
                lastDirectionCheckAt, linesAtDirectionCheck);
    }

    public TriggerState withDirectionCheck(Instant at, int lines) {
        return new TriggerState(lastProgressAt, lastCodeHash, codeLines, failureStreak, failureVerdict,
                lastInterventionAt, at, lines);
    }
}
