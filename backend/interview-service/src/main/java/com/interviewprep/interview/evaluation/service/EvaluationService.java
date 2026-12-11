package com.interviewprep.interview.evaluation.service;

import com.interviewprep.interview.common.config.AsyncConfig;
import com.interviewprep.interview.common.error.NotFoundException;
import com.interviewprep.interview.evaluation.domain.Evaluation;
import com.interviewprep.interview.evaluation.repository.EvaluationRepository;
import com.interviewprep.interview.interviewer.llm.InterviewerLlm;
import com.interviewprep.interview.interviewer.llm.LlmPrompt;
import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.problem.service.ProblemModels.InterviewerBrief;
import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.realtime.SessionEventType;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import com.interviewprep.interview.session.service.SessionEvents;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.submission.service.SubmissionService;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Generates the end-of-interview report asynchronously:
 * facts (judge) + draft (LLM, or heuristic offline) → ScoringPolicy → stored report → weak-topic tracker →
 * EVALUATION_READY pushed to the client. Pending evaluations are resumed after a restart.
 */
@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);
    private static final String HEURISTIC = "heuristic";

    private final EvaluationRepository evaluations;
    private final SessionService sessions;
    private final SubmissionService submissions;
    private final ProblemCatalogService catalog;
    private final InterviewerLlm llm;
    private final WeakTopicTracker tracker;
    private final SessionEventPublisher realtime;
    private final TransactionTemplate tx;
    private final ExecutorService background;
    private final Clock clock;

    public EvaluationService(EvaluationRepository evaluations, SessionService sessions, SubmissionService submissions,
            ProblemCatalogService catalog, InterviewerLlm llm, WeakTopicTracker tracker,
            SessionEventPublisher realtime, TransactionTemplate tx,
            @Qualifier(AsyncConfig.BACKGROUND_EXECUTOR) ExecutorService background, Clock clock) {
        this.evaluations = evaluations;
        this.sessions = sessions;
        this.submissions = submissions;
        this.catalog = catalog;
        this.llm = llm;
        this.tracker = tracker;
        this.realtime = realtime;
        this.tx = tx;
        this.background = background;
        this.clock = clock;
    }

    @EventListener
    public void onSessionEnded(SessionEvents.SessionEnded event) {
        if (event.evaluate()) {
            background.submit(() -> generate(event.sessionId()));
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void resumePending() {
        for (UUID sessionId : sessions.pendingEvaluations()) {
            log.info("Resuming pending evaluation for session {}", sessionId);
            background.submit(() -> generate(sessionId));
        }
    }

    public void generate(UUID sessionId) {
        Evaluation claimed = claim(sessionId);
        if (claimed == null) {
            return;
        }
        try {
            SessionState session = sessions.state(sessionId);
            InterviewerBrief problem = catalog.brief(session.problemId());
            List<MessageView> messages = sessions.messages(sessionId);
            String complexity = complexity(problem);
            EvaluationFacts facts = EvaluationFacts.of(session, submissions.records(sessionId), complexity,
                    problem.tags(), clock.instant());

            String generatedBy = llm.name();
            EvaluationDraft draft = llm.structured(LlmPrompt.plain(EvaluationPrompts.SYSTEM,
                    EvaluationPrompts.user(problem, facts, session.approachSummary(), session.conversationSummary(),
                            messages, session.latestCode())), EvaluationDraft.class).orElse(null);
            if (draft == null) {
                draft = HeuristicEvaluator.evaluate(messages, session.approachSummary(), session.latestCode(), facts);
                generatedBy = HEURISTIC;
            }
            ScoringPolicy.Result result = ScoringPolicy.score(draft, facts);

            EvaluationDraft finalDraft = draft;
            String by = generatedBy;
            tx.executeWithoutResult(status -> {
                Evaluation evaluation = evaluations.findById(claimed.getId()).orElseThrow();
                evaluation.complete(result.scores(), facts.toStats(), result.overall(), result.verdict(),
                        top3(finalDraft.strengths()), top3(finalDraft.improvements()), result.weakTopics(),
                        finalDraft.summary(), by, clock.instant());
                sessions.updateEvaluation(sessionId, EvaluationStatus.READY, result.verdict().name());
            });
            tracker.record(session.userId(), problem.tags(), result.struggled(), result.overall().doubleValue());
            Map<String, Object> payload = new HashMap<>();
            payload.put("verdict", result.verdict());
            payload.put("overallScore", result.overall());
            realtime.publish(sessionId, SessionEventType.EVALUATION_READY, payload);
            log.info("Evaluation ready for session {}: {} ({}) by {}", sessionId, result.verdict(), result.overall(), by);
        } catch (RuntimeException e) {
            log.error("Evaluation failed for session {}", sessionId, e);
            tx.executeWithoutResult(status -> {
                evaluations.findById(claimed.getId()).ifPresent(ev -> ev.fail(clock.instant()));
                sessions.updateEvaluation(sessionId, EvaluationStatus.FAILED, null);
            });
            realtime.publish(sessionId, SessionEventType.EVALUATION_READY, Map.of("status", EvaluationStatus.FAILED));
        }
    }

    /** One generator per session: the unique session_id constraint decides who generates. */
    private Evaluation claim(UUID sessionId) {
        try {
            return tx.execute(status -> {
                Optional<Evaluation> existing = evaluations.findBySessionId(sessionId);
                if (existing.isPresent()) {
                    return existing.get().getStatus() == EvaluationStatus.READY ? null : existing.get();
                }
                return evaluations.saveAndFlush(new Evaluation(sessionId));
            });
        } catch (DataIntegrityViolationException e) {
            return null; // another instance claimed it first
        }
    }

    public Optional<Evaluation> find(UUID userId, UUID sessionId) {
        SessionState session = sessions.ownedState(userId, sessionId);
        if (session.evaluationStatus() == EvaluationStatus.NONE) {
            throw new NotFoundException("Evaluation for session", sessionId);
        }
        return evaluations.findBySessionId(sessionId);
    }

    private static String complexity(InterviewerBrief problem) {
        if (problem.expectedTimeComplexity() == null) {
            return null;
        }
        return problem.expectedTimeComplexity() + " time"
                + (problem.expectedSpaceComplexity() == null ? "" : ", " + problem.expectedSpaceComplexity() + " space");
    }

    private static List<String> top3(List<String> items) {
        return items == null ? List.of() : items.stream().filter(s -> s != null && !s.isBlank()).limit(3).toList();
    }
}
