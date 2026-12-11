package com.interviewprep.interview.submission.service;

import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionEventType;
import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.common.error.ConflictException;
import com.interviewprep.interview.common.error.NotFoundException;
import com.interviewprep.interview.common.error.UnprocessableException;
import com.interviewprep.interview.common.persistence.AfterCommit;
import com.interviewprep.interview.problem.service.ProblemAdminService;
import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.problem.service.ProblemModels.ExecutionSpec;
import com.interviewprep.interview.problem.service.ProblemModels.SampleTest;
import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.realtime.SessionEventType;
import com.interviewprep.interview.session.domain.SnapshotTrigger;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.submission.domain.Submission;
import com.interviewprep.interview.submission.domain.SubmissionResult;
import com.interviewprep.interview.submission.domain.SubmissionStatus;
import com.interviewprep.interview.submission.domain.SubmissionType;
import com.interviewprep.interview.submission.messaging.ExecutionRequestPublisher;
import com.interviewprep.interview.submission.repository.SubmissionRepository;
import com.interviewprep.interview.submission.repository.SubmissionResultRepository;
import com.interviewprep.interview.submission.service.SubmissionViews.FailureInfo;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionCompleted;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionRecord;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionView;
import com.interviewprep.interview.submission.service.SubmissionViews.TestResultView;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Run/Submit pipeline on the interview-service side: validate → persist QUEUED → publish to Kafka after commit →
 * apply worker events idempotently → push results to the client and notify the interviewer.
 */
@Service
public class SubmissionService {

    private static final Logger log = LoggerFactory.getLogger(SubmissionService.class);
    private static final Set<SubmissionStatus> IN_FLIGHT = EnumSet.of(SubmissionStatus.QUEUED, SubmissionStatus.RUNNING);
    private static final int STDERR_EXCERPT = 600;

    private final SubmissionRepository submissions;
    private final SubmissionResultRepository results;
    private final SessionService sessions;
    private final ProblemCatalogService catalog;
    private final ProblemAdminService problemAdmin;
    private final ExecutionRequestFactory requestFactory;
    private final ExecutionRequestPublisher publisher;
    private final SessionEventPublisher realtime;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;

    public SubmissionService(SubmissionRepository submissions, SubmissionResultRepository results,
            SessionService sessions, ProblemCatalogService catalog, ProblemAdminService problemAdmin,
            ExecutionRequestFactory requestFactory, ExecutionRequestPublisher publisher, SessionEventPublisher realtime,
            ApplicationEventPublisher events, TransactionTemplate tx, Clock clock) {
        this.submissions = submissions;
        this.results = results;
        this.sessions = sessions;
        this.catalog = catalog;
        this.problemAdmin = problemAdmin;
        this.requestFactory = requestFactory;
        this.publisher = publisher;
        this.realtime = realtime;
        this.events = events;
        this.tx = tx;
        this.clock = clock;
    }

    // ------------------------------------------------------------------------------------------------ commands

    @Transactional
    public SubmissionView enqueue(UUID userId, UUID sessionId, String code, SubmissionType type) {
        SessionState session = sessions.activeState(userId, sessionId);
        if (type == SubmissionType.RUN && !session.phase().allowsRun()) {
            throw new ConflictException("PHASE_NOT_ALLOWED", "Run becomes available once you discuss your approach");
        }
        if (type == SubmissionType.SUBMIT && !session.phase().allowsSubmit()) {
            throw new ConflictException("PHASE_NOT_ALLOWED", "Submit becomes available in the coding phase");
        }
        sessions.validateCodeSize(code);
        if (submissions.existsBySessionIdAndStatusIn(sessionId, IN_FLIGHT)) {
            throw inProgress();
        }
        ExecutionSpec spec = catalog.executionSpec(session.problemId(), type == SubmissionType.SUBMIT);
        Submission submission;
        try {
            // The partial unique index (one in-flight per session) closes the race between two concurrent clicks.
            submission = submissions.saveAndFlush(new Submission(sessionId, session.problemId(), userId, type,
                    session.language(), code, spec.tests().size()));
        } catch (DataIntegrityViolationException e) {
            throw inProgress();
        }
        sessions.recordSnapshot(sessionId, code, type == SubmissionType.SUBMIT ? SnapshotTrigger.SUBMIT : SnapshotTrigger.RUN);
        sessions.countExecution(sessionId, type == SubmissionType.SUBMIT);
        ExecutionRequest request = requestFactory.build(submission, spec);
        AfterCommit.run(() -> dispatch(request));
        return toView(submission, List.of(), Map.of());
    }

    @Transactional
    public SubmissionView retry(UUID userId, UUID sessionId, UUID submissionId) {
        sessions.activeState(userId, sessionId);
        Submission submission = submissions.findByIdAndSessionId(submissionId, sessionId)
                .orElseThrow(() -> new NotFoundException("Submission", submissionId));
        if (submission.getStatus() != SubmissionStatus.FAILED) {
            throw new ConflictException("NOT_RETRYABLE", "Only failed runs can be retried");
        }
        if (submissions.existsBySessionIdAndStatusIn(sessionId, IN_FLIGHT)) {
            throw inProgress();
        }
        results.deleteBySubmissionId(submissionId);
        if (submissions.requeue(submissionId) != 1) {
            throw new ConflictException("NOT_RETRYABLE", "This run changed state. Reload and try again.");
        }
        Submission requeued = load(submissionId);
        ExecutionSpec spec = catalog.executionSpec(requeued.getProblemId(), requeued.getType() == SubmissionType.SUBMIT);
        ExecutionRequest request = requestFactory.build(requeued, spec);
        AfterCommit.run(() -> dispatch(request));
        return toView(requeued, List.of(), Map.of());
    }

    /** Admin: run the reference solution against every test in the sandbox. */
    @Transactional
    public UUID validateProblem(UUID adminId, UUID problemId) {
        ExecutionSpec spec = catalog.executionSpec(problemId, true);
        if (spec.tests().isEmpty()) {
            throw new UnprocessableException("NO_TESTS", "Add test cases before validating");
        }
        Submission submission = submissions.save(new Submission(null, problemId, adminId, SubmissionType.VALIDATION,
                spec.referenceLanguage(), spec.referenceSolution(), spec.tests().size()));
        problemAdmin.markValidationPending(problemId);
        ExecutionRequest request = requestFactory.build(submission, spec);
        AfterCommit.run(() -> dispatch(request));
        return submission.getId();
    }

    private void dispatch(ExecutionRequest request) {
        publisher.publish(request).whenComplete((ok, error) -> {
            if (error != null) {
                log.error("Could not publish execution {}: {}", request.executionId(), error.getMessage());
                fail(request.executionId(), "The run could not be queued. Please retry.");
            }
        });
    }

    /** Used by the publish-failure path and by the sweeper. */
    public void fail(UUID submissionId, String reason) {
        Submission failed = tx.execute(status -> {
            if (submissions.markFailed(submissionId, reason, clock.instant()) != 1) {
                return null;
            }
            Submission s = load(submissionId);
            if (s.getType() == SubmissionType.VALIDATION) {
                problemAdmin.recordValidation(s.getProblemId(), false, reason);
            }
            return s;
        });
        if (failed != null && failed.getSessionId() != null) {
            notifySession(failed, List.of());
        }
    }

    // ------------------------------------------------------------------------------------------------ worker events

    public void apply(ExecutionEvent event) {
        if (event.type() == ExecutionEventType.RUNNING) {
            Integer updated = tx.execute(status -> submissions.markRunning(event.executionId(), clock.instant()));
            if (updated != null && updated == 1 && event.sessionId() != null) {
                realtime.publish(event.sessionId(), SessionEventType.SUBMISSION_STATUS, Map.of(
                        "submissionId", event.executionId(), "type", event.purpose(), "status", SubmissionStatus.RUNNING));
            }
            return;
        }
        Submission completed = tx.execute(status -> applyCompletion(event));
        if (completed != null && completed.getSessionId() != null) {
            notifySession(completed, event.results());
        }
    }

    /** @return the submission if this event was applied, null if it was a duplicate or unknown */
    private Submission applyCompletion(ExecutionEvent event) {
        Submission s = submissions.findById(event.executionId()).orElse(null);
        if (s == null) {
            log.warn("Result for unknown execution {}", event.executionId());
            return null;
        }
        boolean infrastructureFailure = event.overallVerdict() == Verdict.INTERNAL_ERROR;
        if (s.getStatus() == SubmissionStatus.DONE
                || (s.getStatus() == SubmissionStatus.FAILED && infrastructureFailure)) {
            return null; // duplicate delivery
        }
        results.deleteBySubmissionId(s.getId());
        int passed = 0;
        for (TestResultPayload r : event.results()) {
            results.save(new SubmissionResult(s.getId(), r.testCaseId(), r.orderNo(), r.hidden(), r.verdict(),
                    r.runtimeMs(), r.memoryKb(), r.stdout(), r.stderr(), r.message()));
            if (r.verdict() == Verdict.ACCEPTED) {
                passed++;
            }
        }
        SubmissionStatus status = infrastructureFailure ? SubmissionStatus.FAILED : SubmissionStatus.DONE;
        if (submissions.complete(s.getId(), status, event.overallVerdict(), passed, event.compileOutput(),
                clock.instant()) != 1) {
            return null;
        }
        if (s.getType() == SubmissionType.VALIDATION) {
            problemAdmin.recordValidation(s.getProblemId(), event.overallVerdict() == Verdict.ACCEPTED,
                    validationMessage(event, s.getTotalCount()));
        }
        return load(s.getId());
    }

    private void notifySession(Submission s, List<TestResultPayload> raw) {
        SubmissionView view = view(s.getId());
        realtime.publish(s.getSessionId(), SessionEventType.SUBMISSION_RESULT, view);
        FailureInfo failure = raw.stream()
                .filter(r -> r.verdict() != Verdict.ACCEPTED && r.verdict() != Verdict.SKIPPED)
                .findFirst()
                .map(r -> new FailureInfo(r.orderNo(), r.hidden(), r.verdict(), excerpt(r.stderr())))
                .orElse(null);
        events.publishEvent(new SubmissionCompleted(s.getSessionId(), s.getId(), s.getType(), s.getStatus(),
                s.getOverallVerdict(), view.passedCount() == null ? 0 : view.passedCount(),
                s.getTotalCount() == null ? 0 : s.getTotalCount(), s.getCompileOutput(), failure));
    }

    // ------------------------------------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public List<SubmissionView> list(UUID userId, UUID sessionId) {
        sessions.ownedState(userId, sessionId);
        return submissions.findTop20BySessionIdOrderByCreatedAtDesc(sessionId).stream()
                .map(s -> view(s.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SubmissionView get(UUID userId, UUID sessionId, UUID submissionId) {
        sessions.ownedState(userId, sessionId);
        Submission s = submissions.findByIdAndSessionId(submissionId, sessionId)
                .orElseThrow(() -> new NotFoundException("Submission", submissionId));
        return view(s.getId());
    }

    @Transactional(readOnly = true)
    public Optional<SubmissionView> latest(UUID sessionId) {
        return submissions.findFirstBySessionIdOrderByCreatedAtDesc(sessionId).map(s -> view(s.getId()));
    }

    /** Chronological history of a session, for the interviewer, the evaluation and replay. */
    @Transactional(readOnly = true)
    public List<SubmissionRecord> records(UUID sessionId) {
        return submissions.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .map(s -> new SubmissionRecord(s.getId(), s.getType(), s.getStatus(), s.getOverallVerdict(),
                        s.getPassedCount(), s.getTotalCount(), s.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UUID> stuck(java.time.Duration olderThan) {
        return submissions.findStuck(IN_FLIGHT, clock.instant().minus(olderThan));
    }

    @Transactional(readOnly = true)
    public SubmissionView view(UUID submissionId) {
        Submission s = load(submissionId);
        Map<UUID, SampleTest> samples = catalog.samplesById(s.getProblemId());
        return toView(s, results.findBySubmissionIdOrderByOrderNoAsc(submissionId), samples);
    }

    private static SubmissionView toView(Submission s, List<SubmissionResult> rs, Map<UUID, SampleTest> samples) {
        List<TestResultView> views = rs.stream().map(r -> {
            SampleTest sample = r.isHidden() ? null : samples.get(r.getTestCaseId());
            return new TestResultView(r.getTestCaseId(), r.getOrderNo(), r.isHidden(), r.getVerdict(),
                    r.getRuntimeMs(), r.getMemoryKb(), sample == null ? null : sample.input(),
                    sample == null ? null : sample.expectedOutput(), r.getStdout(), r.getStderr(), r.getMessage());
        }).toList();
        return new SubmissionView(s.getId(), s.getType(), s.getStatus(), s.getOverallVerdict(), s.getPassedCount(),
                s.getTotalCount(), s.getCompileOutput(), s.getCreatedAt(), s.getCompletedAt(), views);
    }

    private Submission load(UUID id) {
        return submissions.findById(id).orElseThrow(() -> new NotFoundException("Submission", id));
    }

    private static ConflictException inProgress() {
        return new ConflictException("SUBMISSION_IN_PROGRESS", "Your previous run is still in progress");
    }

    private static String validationMessage(ExecutionEvent event, Integer total) {
        if (event.overallVerdict() == Verdict.ACCEPTED) {
            return "All " + total + " tests passed";
        }
        if (event.overallVerdict() == Verdict.COMPILATION_ERROR) {
            return "Reference solution does not compile: " + excerpt(event.compileOutput());
        }
        return event.results().stream()
                .filter(r -> r.verdict() != Verdict.ACCEPTED && r.verdict() != Verdict.SKIPPED)
                .findFirst()
                .map(r -> "Test #" + r.orderNo() + ": " + r.verdict())
                .orElse(String.valueOf(event.overallVerdict()));
    }

    private static String excerpt(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.length() <= STDERR_EXCERPT ? s : s.substring(0, STDERR_EXCERPT) + "...";
    }
}
