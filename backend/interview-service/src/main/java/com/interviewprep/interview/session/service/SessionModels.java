package com.interviewprep.interview.session.service;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.session.domain.CodeSnapshot;
import com.interviewprep.interview.session.domain.CodingSession;
import com.interviewprep.interview.session.domain.EndReason;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import com.interviewprep.interview.session.domain.HintUsage;
import com.interviewprep.interview.session.domain.MessageRole;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.domain.SessionMessage;
import com.interviewprep.interview.session.domain.SnapshotTrigger;
import java.time.Instant;
import java.util.UUID;

/** Read models the session module hands to other modules and to its own web layer. */
public final class SessionModels {

    private SessionModels() {
    }

    /** Immutable copy of a session's state, for the interviewer and evaluation (never the JPA entity). */
    public record SessionState(
            UUID id, UUID userId, UUID problemId, Language language, Difficulty difficulty, String requestedTopic,
            String targetCompany, Phase phase, Instant phaseChangedAt, Instant startedAt, Instant endsAt,
            Instant endedAt, EndReason endReason, int durationLimitMin, int hintsUsed, int maxHintLevel, int runCount,
            int submitCount, String approachSummary, String conversationSummary, int summarizedMessageCount,
            String latestCode, EvaluationStatus evaluationStatus, String finalVerdict, boolean warned15,
            boolean warned5) {

        public static SessionState of(CodingSession s) {
            return new SessionState(s.getId(), s.getUserId(), s.getProblemId(), s.getLanguage(), s.getDifficulty(),
                    s.getRequestedTopic(), s.getTargetCompany(), s.getPhase(), s.getPhaseChangedAt(),
                    s.getStartedAt(), s.getEndsAt(), s.getEndedAt(), s.getEndReason(), s.getDurationLimitMin(),
                    s.getHintsUsed(), s.getMaxHintLevel(), s.getRunCount(), s.getSubmitCount(),
                    s.getApproachSummary(), s.getConversationSummary(), s.getSummarizedMessageCount(),
                    s.getLatestCode(), s.getEvaluationStatus(), s.getFinalVerdict(), s.isWarned15(), s.isWarned5());
        }

        public long minutesLeft(Instant now) {
            return Math.max(0, java.time.Duration.between(now, endsAt).toMinutes());
        }

        public long minutesElapsed(Instant now) {
            Instant end = endedAt != null ? endedAt : now;
            return Math.max(0, java.time.Duration.between(startedAt, end).toMinutes());
        }
    }

    public record MessageView(UUID id, MessageRole role, String content, Phase phase, Instant createdAt) {

        public static MessageView of(SessionMessage m) {
            return new MessageView(m.getId(), m.getRole(), m.getContent(), m.getPhase(), m.getCreatedAt());
        }
    }

    public record SnapshotRecord(UUID id, String code, SnapshotTrigger trigger, Instant createdAt) {

        public static SnapshotRecord of(CodeSnapshot s) {
            return new SnapshotRecord(s.getId(), s.getCode(), s.getTrigger(), s.getCreatedAt());
        }
    }

    public record HintRecord(int level, String content, Instant createdAt) {

        public static HintRecord of(HintUsage h) {
            return new HintRecord(h.getLevel(), h.getContent(), h.getCreatedAt());
        }
    }
}
