package com.interviewprep.interview.evaluation.service;

import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.submission.service.SubmissionService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Merges transcript, code snapshots, runs and hints into one timeline for the replay page. */
@Service
public class ReplayService {

    private final SessionService sessions;
    private final SubmissionService submissions;
    private final ProblemCatalogService catalog;

    public ReplayService(SessionService sessions, SubmissionService submissions, ProblemCatalogService catalog) {
        this.sessions = sessions;
        this.submissions = submissions;
        this.catalog = catalog;
    }

    public ReplayView replay(UUID userId, UUID sessionId) {
        SessionState session = sessions.ownedState(userId, sessionId);
        List<ReplayEvent> events = new ArrayList<>();
        sessions.messages(sessionId).forEach(m -> events.add(new ReplayEvent(m.createdAt(), "MESSAGE", m.role().name(),
                m.phase().name(), m.content(), null, null, null, null, null, null)));
        sessions.snapshots(sessionId).forEach(s -> events.add(new ReplayEvent(s.createdAt(), "SNAPSHOT", null, null,
                s.code(), s.trigger().name(), null, null, null, null, null)));
        submissions.records(sessionId).forEach(s -> events.add(new ReplayEvent(s.createdAt(), "SUBMISSION", null, null,
                null, null, s.type().name(), s.overallVerdict() == null ? null : s.overallVerdict().name(),
                s.passedCount(), s.totalCount(), null)));
        sessions.hints(sessionId).forEach(h -> events.add(new ReplayEvent(h.createdAt(), "HINT", null, null,
                h.content(), null, null, null, null, null, h.level())));
        events.sort(Comparator.comparing(ReplayEvent::at));
        return new ReplayView(sessionId, catalog.label(session.problemId()).title(), session.startedAt(),
                session.endedAt(), events);
    }

    public record ReplayView(UUID sessionId, String problemTitle, Instant startedAt, Instant endedAt,
            List<ReplayEvent> events) {
    }

    /** One timeline entry; only the fields relevant to {@code kind} are set (see docs/LLD.md section 7). */
    public record ReplayEvent(Instant at, String kind, String role, String phase, String content, String trigger,
            String submissionType, String verdict, Integer passedCount, Integer totalCount, Integer level) {
    }
}
