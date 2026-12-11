package com.interviewprep.interview.session.service;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.error.BadRequestException;
import com.interviewprep.interview.common.error.ConflictException;
import com.interviewprep.interview.common.error.NotFoundException;
import com.interviewprep.interview.common.error.UnprocessableException;
import com.interviewprep.interview.common.persistence.AfterCommit;
import com.interviewprep.interview.common.persistence.Ids;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.realtime.SessionEventType;
import com.interviewprep.interview.session.domain.CodeSnapshot;
import com.interviewprep.interview.session.domain.CodingSession;
import com.interviewprep.interview.session.domain.EndReason;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import com.interviewprep.interview.session.domain.HintUsage;
import com.interviewprep.interview.session.domain.MessageRole;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.domain.SessionMessage;
import com.interviewprep.interview.session.domain.SnapshotTrigger;
import com.interviewprep.interview.session.repository.CodeSnapshotRepository;
import com.interviewprep.interview.session.repository.CodingSessionRepository;
import com.interviewprep.interview.session.repository.HintUsageRepository;
import com.interviewprep.interview.session.repository.SessionMessageRepository;
import com.interviewprep.interview.session.service.SessionModels.HintRecord;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionModels.SnapshotRecord;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owns the interview lifecycle: start, phase changes, transcript, code snapshots, hints bookkeeping and ending.
 * Side effects (WebSocket pushes, domain events) fire after commit.
 */
@Service
public class SessionService {

    private static final int APPROACH_SUMMARY_MAX = 2000;

    private final CodingSessionRepository sessions;
    private final SessionMessageRepository messages;
    private final CodeSnapshotRepository snapshots;
    private final HintUsageRepository hints;
    private final ProblemCatalogService catalog;
    private final ApplicationEventPublisher events;
    private final SessionEventPublisher realtime;
    private final SessionProperties properties;
    private final Clock clock;

    public SessionService(CodingSessionRepository sessions, SessionMessageRepository messages,
            CodeSnapshotRepository snapshots, HintUsageRepository hints, ProblemCatalogService catalog,
            ApplicationEventPublisher events, SessionEventPublisher realtime, SessionProperties properties,
            Clock clock) {
        this.sessions = sessions;
        this.messages = messages;
        this.snapshots = snapshots;
        this.hints = hints;
        this.catalog = catalog;
        this.events = events;
        this.realtime = realtime;
        this.properties = properties;
        this.clock = clock;
    }

    // ------------------------------------------------------------------------------------------------ lifecycle

    /** Starts an interview. An interview already in progress is closed first (one active session per user). */
    @Transactional
    public SessionState start(UUID userId, Difficulty difficulty, String topic, Language language,
            String targetCompany) {
        if (!properties.languages().contains(language)) {
            throw new BadRequestException("LANGUAGE_NOT_SUPPORTED", language.label() + " is not available yet");
        }
        sessions.findFirstByUserIdAndPhaseIn(userId, Phase.ACTIVE)
                .ifPresent(previous -> finish(previous, EndReason.REPLACED));
        String normalizedTopic = topic == null || topic.isBlank() || topic.equalsIgnoreCase("random")
                ? null : topic.strip().toLowerCase();
        UUID problemId = catalog.pick(difficulty, normalizedTopic, sessions.findAttemptedProblemIds(userId))
                .orElseThrow(() -> new UnprocessableException("NO_PROBLEM_AVAILABLE",
                        "No " + difficulty + " problem" + (normalizedTopic == null ? "" : " on " + normalizedTopic)
                                + " is available. Try another topic or difficulty."));
        CodingSession session = sessions.saveAndFlush(new CodingSession(userId, problemId, language, difficulty,
                normalizedTopic, blankToNull(targetCompany), clock.instant(), properties.durationMin()));
        UUID sessionId = session.getId();
        AfterCommit.run(() -> events.publishEvent(new SessionEvents.SessionStarted(sessionId, userId)));
        return SessionState.of(session);
    }

    @Transactional
    public SessionState changePhase(UUID userId, UUID sessionId, Phase target) {
        CodingSession session = requireActive(userId, sessionId);
        if (session.getPhase() == target) {
            return SessionState.of(session);
        }
        if (!PhaseStateMachine.canTransition(session.getPhase(), target)) {
            throw new ConflictException("INVALID_PHASE_TRANSITION",
                    "Can't move from " + session.getPhase() + " to " + target);
        }
        if (!transition(sessionId, session.getPhase(), target, true)) {
            throw new ConflictException("CONCURRENT_MODIFICATION", "The interview phase just changed. Reload and retry.");
        }
        return state(sessionId);
    }

    /** Phase change made by the system (e.g. accepted Submit → REVIEW). Returns false if the session moved on. */
    @Transactional
    public boolean advancePhase(UUID sessionId, Phase from, Phase to) {
        return PhaseStateMachine.canTransition(from, to) && transition(sessionId, from, to, false);
    }

    private boolean transition(UUID sessionId, Phase from, Phase to, boolean userInitiated) {
        if (sessions.transition(sessionId, from, to, clock.instant()) != 1) {
            return false;
        }
        if (to == Phase.CODING && (from == Phase.APPROACH || from == Phase.INTRO)) {
            sessions.updateApproachSummary(sessionId, approachSummary(sessionId));
        }
        AfterCommit.run(() -> {
            realtime.publish(sessionId, SessionEventType.PHASE_CHANGED, Map.of("phase", to, "previousPhase", from));
            events.publishEvent(new SessionEvents.PhaseChanged(sessionId, from, to, userInitiated));
        });
        return true;
    }

    /** What the candidate said while discussing the approach: later compared with their code and used in evaluation. */
    private String approachSummary(UUID sessionId) {
        String said = messages.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .filter(m -> m.getRole() == MessageRole.USER && m.getPhase() == Phase.APPROACH)
                .map(SessionMessage::getContent)
                .collect(Collectors.joining("\n"));
        return said.length() > APPROACH_SUMMARY_MAX ? said.substring(0, APPROACH_SUMMARY_MAX) : said;
    }

    @Transactional
    public SessionState end(UUID userId, UUID sessionId) {
        finish(requireActive(userId, sessionId), EndReason.USER_ENDED);
        return state(sessionId);
    }

    /** Called by the timer when ends_at (+ grace) has passed. */
    @Transactional
    public void expire(UUID sessionId) {
        sessions.findById(sessionId).filter(s -> s.getPhase().isActive()).ifPresent(s -> finish(s, EndReason.TIME_UP));
    }

    /**
     * Ends a session. A candidate who ends it themselves is always evaluated; one who ran out of time or replaced it is
     * evaluated only if they ran any code, otherwise the session counts as abandoned.
     */
    private void finish(CodingSession session, EndReason reason) {
        boolean triedSomething = session.getRunCount() + session.getSubmitCount() > 0;
        boolean evaluate = reason == EndReason.USER_ENDED || triedSomething;
        Phase finalPhase = evaluate ? Phase.COMPLETED : Phase.ABANDONED;
        EvaluationStatus evaluation = evaluate ? EvaluationStatus.PENDING : EvaluationStatus.NONE;
        int updated = sessions.end(session.getId(), finalPhase, reason, evaluation, clock.instant(), Phase.ACTIVE);
        if (updated != 1) {
            return; // already ended by a concurrent request or the timer
        }
        UUID sessionId = session.getId();
        AfterCommit.run(() -> {
            realtime.publish(sessionId, SessionEventType.SESSION_ENDED, Map.of("phase", finalPhase, "reason", reason));
            events.publishEvent(new SessionEvents.SessionEnded(sessionId, finalPhase, reason, evaluate));
        });
    }

    // ------------------------------------------------------------------------------------------------ transcript

    @Transactional
    public MessageView postUserMessage(UUID userId, UUID sessionId, String content) {
        CodingSession session = requireActive(userId, sessionId);
        String text = content == null ? "" : content.strip();
        if (text.isEmpty()) {
            throw new BadRequestException("EMPTY_MESSAGE", "Message is empty");
        }
        if (text.length() > properties.maxMessageChars()) {
            throw new BadRequestException("MESSAGE_TOO_LONG",
                    "Messages are limited to " + properties.maxMessageChars() + " characters");
        }
        SessionMessage message = messages.save(new SessionMessage(Ids.uuidV7(), sessionId, MessageRole.USER, text,
                session.getPhase(), clock.instant()));
        MessageView view = MessageView.of(message);
        AfterCommit.run(() -> {
            realtime.publish(sessionId, SessionEventType.USER_MESSAGE, view);
            events.publishEvent(new SessionEvents.UserMessagePosted(sessionId, view.id(), text, view.phase()));
        });
        return view;
    }

    /** Persists a finished AI reply under the id it was streamed with. */
    @Transactional
    public MessageView appendAiMessage(UUID sessionId, UUID messageId, String content) {
        CodingSession session = load(sessionId);
        return MessageView.of(messages.save(new SessionMessage(messageId, sessionId, MessageRole.AI, content,
                session.getPhase(), clock.instant())));
    }

    @Transactional(readOnly = true)
    public List<MessageView> messages(UUID sessionId) {
        return messages.findBySessionIdOrderByCreatedAtAsc(sessionId).stream().map(MessageView::of).toList();
    }

    @Transactional
    public void updateConversationSummary(UUID sessionId, String summary, int summarizedCount) {
        sessions.updateConversationSummary(sessionId, summary, summarizedCount);
    }

    // ------------------------------------------------------------------------------------------------ code

    public void validateCodeSize(String code) {
        if (code == null) {
            throw new BadRequestException("EMPTY_CODE", "Code is required");
        }
        if (code.getBytes(StandardCharsets.UTF_8).length > properties.maxCodeBytes()) {
            throw new BadRequestException("CODE_TOO_LARGE",
                    "Code is limited to " + properties.maxCodeBytes() / 1024 + " KB");
        }
    }

    /** Debounced snapshot from the editor (the candidate paused typing). Identical code is ignored. */
    @Transactional
    public void recordIdleSnapshot(UUID userId, UUID sessionId, String code) {
        requireActive(userId, sessionId);
        validateCodeSize(code);
        recordSnapshot(sessionId, code, SnapshotTrigger.IDLE);
    }

    /** Snapshot taken by Run/Submit (always stored: it's the code that was executed). */
    @Transactional
    public void recordSnapshot(UUID sessionId, String code, SnapshotTrigger trigger) {
        String hash = sha256(code);
        Optional<CodeSnapshot> previous = snapshots.findFirstBySessionIdOrderByCreatedAtDesc(sessionId);
        if (trigger == SnapshotTrigger.IDLE && previous.map(p -> p.getCodeHash().equals(hash)).orElse(false)) {
            return;
        }
        snapshots.save(new CodeSnapshot(sessionId, code, hash, trigger));
        sessions.updateLatestCode(sessionId, code);
        String previousCode = previous.map(CodeSnapshot::getCode).orElse(null);
        AfterCommit.run(() -> events.publishEvent(
                new SessionEvents.CodeSnapshotTaken(sessionId, code, previousCode, trigger)));
    }

    /** The code as it was at a point in time (the latest snapshot at or before it). */
    @Transactional(readOnly = true)
    public Optional<String> codeAt(UUID sessionId, Instant at) {
        return snapshots.findFirstBySessionIdAndCreatedAtLessThanEqualOrderByCreatedAtDesc(sessionId, at)
                .map(CodeSnapshot::getCode);
    }

    @Transactional(readOnly = true)
    public List<SnapshotRecord> snapshots(UUID sessionId) {
        return snapshots.findBySessionIdOrderByCreatedAtAsc(sessionId).stream().map(SnapshotRecord::of).toList();
    }

    @Transactional
    public void countExecution(UUID sessionId, boolean submit) {
        if (submit) {
            sessions.incrementSubmits(sessionId);
        } else {
            sessions.incrementRuns(sessionId);
        }
    }

    // ------------------------------------------------------------------------------------------------ hints

    /** @return false if another request already took this hint level (CAS on hints_used) */
    @Transactional
    public boolean recordHint(UUID sessionId, int level, String content) {
        if (sessions.recordHint(sessionId, level) != 1) {
            return false;
        }
        hints.save(new HintUsage(sessionId, level, content));
        return true;
    }

    @Transactional(readOnly = true)
    public List<HintRecord> hints(UUID sessionId) {
        return hints.findBySessionIdOrderByLevelAsc(sessionId).stream().map(HintRecord::of).toList();
    }

    // ------------------------------------------------------------------------------------------------ evaluation

    @Transactional
    public void updateEvaluation(UUID sessionId, EvaluationStatus status, String verdict) {
        sessions.updateEvaluation(sessionId, status, verdict);
    }

    // ------------------------------------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public SessionState state(UUID sessionId) {
        return SessionState.of(load(sessionId));
    }

    @Transactional(readOnly = true)
    public SessionState ownedState(UUID userId, UUID sessionId) {
        return SessionState.of(requireOwned(userId, sessionId));
    }

    /** Owned and still in progress; otherwise 404 (not yours / unknown) or 409 (already over). */
    @Transactional(readOnly = true)
    public SessionState activeState(UUID userId, UUID sessionId) {
        return SessionState.of(requireActive(userId, sessionId));
    }

    @Transactional(readOnly = true)
    public boolean isOwner(UUID userId, UUID sessionId) {
        return sessions.existsByIdAndUserId(sessionId, userId);
    }

    @Transactional(readOnly = true)
    public List<SessionState> history(UUID userId) {
        return sessions.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream().map(SessionState::of).toList();
    }

    @Transactional(readOnly = true)
    public Optional<SessionState> active(UUID userId) {
        return sessions.findFirstByUserIdAndPhaseIn(userId, Phase.ACTIVE).map(SessionState::of);
    }

    /** Sessions whose evaluation was requested but never finished (e.g. the app restarted mid-generation). */
    @Transactional(readOnly = true)
    public List<UUID> pendingEvaluations() {
        return sessions.findByEvaluationStatus(EvaluationStatus.PENDING).stream().map(CodingSession::getId).toList();
    }

    @Transactional(readOnly = true)
    public List<SessionState> allActive() {
        return sessions.findByPhaseIn(Phase.ACTIVE).stream().map(SessionState::of).toList();
    }

    @Transactional
    public boolean markWarned(UUID sessionId, int minutesLeft) {
        return (minutesLeft == 15 ? sessions.markWarned15(sessionId) : sessions.markWarned5(sessionId)) == 1;
    }

    public Instant now() {
        return clock.instant();
    }

    private CodingSession load(UUID sessionId) {
        return sessions.findById(sessionId).orElseThrow(() -> new NotFoundException("Session", sessionId));
    }

    /** 404 for someone else's session: don't confirm that the id exists. */
    private CodingSession requireOwned(UUID userId, UUID sessionId) {
        return sessions.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new NotFoundException("Session", sessionId));
    }

    private CodingSession requireActive(UUID userId, UUID sessionId) {
        CodingSession session = requireOwned(userId, sessionId);
        if (!session.getPhase().isActive()) {
            throw new ConflictException("SESSION_NOT_ACTIVE", "This interview has already ended");
        }
        return session;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
