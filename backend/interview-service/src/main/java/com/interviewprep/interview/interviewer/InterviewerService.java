package com.interviewprep.interview.interviewer;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.interviewer.llm.DirectionAssessment;
import com.interviewprep.interview.interviewer.llm.LlmPrompt;
import com.interviewprep.interview.interviewer.prompt.ActionInput;
import com.interviewprep.interview.interviewer.prompt.InterviewContext;
import com.interviewprep.interview.interviewer.prompt.InterviewContextBuilder;
import com.interviewprep.interview.interviewer.prompt.InterviewerAction;
import com.interviewprep.interview.interviewer.prompt.Prompts;
import com.interviewprep.interview.interviewer.trigger.InterventionPolicy;
import com.interviewprep.interview.interviewer.trigger.TriggerState;
import com.interviewprep.interview.interviewer.trigger.TriggerStateStore;
import com.interviewprep.interview.session.domain.EndReason;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionEvents;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.submission.domain.SubmissionType;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionCompleted;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * The interviewer's brain: reacts to session and submission events and decides whether and what to say. Every
 * decision runs on the session's serial task queue, never on the request or Kafka thread.
 */
@Service
public class InterviewerService {

    private static final Logger log = LoggerFactory.getLogger(InterviewerService.class);

    private final SessionTaskQueue queue;
    private final AiTurnRunner turns;
    private final InterviewContextBuilder contextBuilder;
    private final TriggerStateStore triggerStore;
    private final InterventionPolicy policy;
    private final SessionService sessions;
    private final InterviewerProperties properties;
    private final Clock clock;

    public InterviewerService(SessionTaskQueue queue, AiTurnRunner turns, InterviewContextBuilder contextBuilder,
            TriggerStateStore triggerStore, SessionService sessions, InterviewerProperties properties, Clock clock) {
        this.queue = queue;
        this.turns = turns;
        this.contextBuilder = contextBuilder;
        this.triggerStore = triggerStore;
        this.sessions = sessions;
        this.properties = properties;
        this.clock = clock;
        this.policy = new InterventionPolicy(new InterventionPolicy.Settings(properties.idleNudgeAfter(),
                properties.interventionCooldown(), properties.failureStreak(), properties.directionCheckInterval(),
                properties.directionMinNewLines()));
    }

    // ------------------------------------------------------------------------------------------------ events

    @EventListener
    public void onStarted(SessionEvents.SessionStarted event) {
        queue.submit(event.sessionId(), () -> {
            sleep(properties.introDelay().toMillis()); // let the freshly opened page subscribe first
            turns.speak(event.sessionId(), InterviewerAction.INTRO, ActionInput.none());
        });
    }

    @EventListener
    public void onUserMessage(SessionEvents.UserMessagePosted event) {
        queue.submit(event.sessionId(),
                () -> turns.speak(event.sessionId(), InterviewerAction.ANSWER, ActionInput.message(event.content())));
    }

    @EventListener
    public void onPhaseChanged(SessionEvents.PhaseChanged event) {
        if (!event.userInitiated()) {
            return; // system-driven changes (accepted Submit) are narrated by the code that made them
        }
        InterviewerAction action = switch (event.to()) {
            case APPROACH -> InterviewerAction.ASK_APPROACH;
            case CODING -> event.from() == Phase.REVIEW ? null : InterviewerAction.START_CODING;
            case REVIEW -> InterviewerAction.START_REVIEW;
            default -> null;
        };
        if (action != null) {
            queue.submit(event.sessionId(), () -> turns.speak(event.sessionId(), action, ActionInput.none()));
        }
    }

    @EventListener
    public void onTimeMilestone(SessionEvents.TimeMilestone event) {
        queue.submit(event.sessionId(), () -> turns.speak(event.sessionId(), InterviewerAction.TIME_CHECK,
                ActionInput.count(event.minutesLeft())));
    }

    @EventListener
    public void onSessionEnded(SessionEvents.SessionEnded event) {
        if (event.reason() == EndReason.USER_ENDED || event.reason() == EndReason.TIME_UP) {
            String reason = event.reason() == EndReason.TIME_UP ? "time is up" : "the candidate ended it";
            queue.submit(event.sessionId(), () -> turns.speak(event.sessionId(), InterviewerAction.WRAP_UP,
                    ActionInput.reason(reason)));
        }
    }

    @EventListener
    public void onSnapshot(SessionEvents.CodeSnapshotTaken event) {
        queue.submit(event.sessionId(), () -> handleSnapshot(event));
    }

    @EventListener
    public void onSubmissionCompleted(SubmissionCompleted event) {
        queue.submit(event.sessionId(), () -> handleSubmission(event));
    }

    /** Called by the heartbeat for active CODING sessions. */
    public void checkIdle(SessionState session) {
        Instant now = clock.instant();
        TriggerState state = triggerStore.load(session.id());
        if (policy.idleNudgeDue(state, session.phase(), session.phaseChangedAt(), now)
                && triggerStore.tryClaim(session.id(), "idle", properties.interventionCooldown())) {
            int idleMinutes = (int) policy.idleMinutes(state, session.phaseChangedAt(), now);
            triggerStore.save(session.id(), state.withIntervention(now));
            queue.submit(session.id(), () -> turns.speak(session.id(), InterviewerAction.IDLE_NUDGE,
                    ActionInput.count(idleMinutes)));
        }
    }

    // ------------------------------------------------------------------------------------------------ handlers

    private void handleSnapshot(SessionEvents.CodeSnapshotTaken event) {
        UUID sessionId = event.sessionId();
        Instant now = clock.instant();
        TriggerState state = policy.onSnapshot(triggerStore.load(sessionId), normalizedHash(event.code()),
                (int) event.code().lines().filter(l -> !l.isBlank()).count(), now);
        SessionState session = sessions.state(sessionId);
        boolean hasApproach = session.approachSummary() != null && !session.approachSummary().isBlank();
        if (policy.directionCheckDue(state, session.phase(), hasApproach, now)) {
            state = state.withDirectionCheck(now, state.codeLines());
            triggerStore.save(sessionId, state);
            Optional<String> concern = directionConcern(sessionId);
            if (concern.isPresent()) {
                triggerStore.save(sessionId, state.withIntervention(now));
                turns.speak(sessionId, InterviewerAction.WRONG_DIRECTION, ActionInput.concern(concern.get()));
            }
            return;
        }
        triggerStore.save(sessionId, state);
    }

    private Optional<String> directionConcern(UUID sessionId) {
        InterviewContext ctx = contextBuilder.build(sessionId);
        if (ctx.code() == null) {
            return Optional.empty();
        }
        return turns.llm()
                .structured(LlmPrompt.plain(Prompts.system(ctx), Prompts.directionUser(ctx)), DirectionAssessment.class)
                .filter(a -> !a.onTrack() && a.concern() != null && !a.concern().isBlank())
                .map(DirectionAssessment::concern);
    }

    private void handleSubmission(SubmissionCompleted event) {
        UUID sessionId = event.sessionId();
        SessionState session = sessions.state(sessionId);
        if (!session.phase().isActive()) {
            return;
        }
        Instant now = clock.instant();
        boolean accepted = event.type() == SubmissionType.SUBMIT && event.overallVerdict() == Verdict.ACCEPTED;
        InterventionPolicy.SubmissionOutcome outcome = policy.onSubmission(triggerStore.load(sessionId), event.type(),
                event.overallVerdict(), now);
        if (accepted && session.phase() == Phase.CODING && sessions.advancePhase(sessionId, Phase.CODING, Phase.REVIEW)) {
            triggerStore.save(sessionId, outcome.state());
            turns.speak(sessionId, InterviewerAction.ACCEPTED, ActionInput.none());
            return;
        }
        if (outcome.intervene()) {
            triggerStore.save(sessionId, outcome.state().withIntervention(now));
            log.debug("Failure streak in session {}: {}", sessionId, event.overallVerdict());
            turns.speak(sessionId, InterviewerAction.FAILURE_STREAK,
                    ActionInput.failures(event.overallVerdict(), properties.failureStreak()));
            return;
        }
        triggerStore.save(sessionId, outcome.state());
    }

    /** Comments and whitespace don't count as progress. */
    static String normalizedHash(String code) {
        String normalized = code.replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("(?m)^\\s*#.*$", "")
                .replaceAll("\\s+", "");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
