package com.interviewprep.interview.session.service;

import com.interviewprep.interview.session.domain.EndReason;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.domain.SnapshotTrigger;
import java.util.UUID;

/**
 * Domain events published by the session module (Spring application events). Downstream modules (interviewer,
 * evaluation) listen to them, so the session module never has to know they exist.
 */
public final class SessionEvents {

    private SessionEvents() {
    }

    public record SessionStarted(UUID sessionId, UUID userId) {
    }

    /** @param userInitiated false when the interviewer moved the phase (e.g. accepted Submit → REVIEW) */
    public record PhaseChanged(UUID sessionId, Phase from, Phase to, boolean userInitiated) {
    }

    public record UserMessagePosted(UUID sessionId, UUID messageId, String content, Phase phase) {
    }

    public record CodeSnapshotTaken(UUID sessionId, String code, String previousCode, SnapshotTrigger trigger) {
    }

    public record TimeMilestone(UUID sessionId, int minutesLeft) {
    }

    /** @param evaluate whether an evaluation should be generated (false for abandoned sessions) */
    public record SessionEnded(UUID sessionId, Phase phase, EndReason reason, boolean evaluate) {
    }
}
