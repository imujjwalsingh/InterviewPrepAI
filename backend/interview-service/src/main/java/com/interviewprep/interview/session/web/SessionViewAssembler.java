package com.interviewprep.interview.session.web;

import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.problem.service.ProblemModels.ProblemLabel;
import com.interviewprep.interview.session.service.LatestSubmissionProvider;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.session.web.dto.SessionDtos;
import com.interviewprep.interview.session.web.dto.SessionDtos.SessionSummary;
import com.interviewprep.interview.session.web.dto.SessionDtos.SessionView;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Builds the full session snapshot a client needs to render (or re-render after a reconnect) the interview room. */
@Component
public class SessionViewAssembler {

    private final SessionService sessions;
    private final ProblemCatalogService catalog;
    private final ObjectProvider<LatestSubmissionProvider> latestSubmission;

    public SessionViewAssembler(SessionService sessions, ProblemCatalogService catalog,
            ObjectProvider<LatestSubmissionProvider> latestSubmission) {
        this.sessions = sessions;
        this.catalog = catalog;
        this.latestSubmission = latestSubmission;
    }

    public SessionView view(SessionState s) {
        Object submission = latestSubmission.stream().findFirst()
                .flatMap(p -> p.latestView(s.id()))
                .orElse(null);
        return new SessionView(s.id(), s.phase(), s.language(), s.difficulty(), s.requestedTopic(), s.targetCompany(),
                s.startedAt(), s.endsAt(), s.endedAt(), s.endReason(), s.durationLimitMin(), s.hintsUsed(),
                SessionDtos.MAX_HINTS, s.runCount(), s.submitCount(), s.evaluationStatus(), s.finalVerdict(),
                catalog.candidateView(s.problemId(), s.language()), sessions.messages(s.id()), s.latestCode(),
                submission);
    }

    public List<SessionSummary> summaries(List<SessionState> states) {
        Map<java.util.UUID, ProblemLabel> labels = catalog.labels(states.stream().map(SessionState::problemId).toList());
        return states.stream().map(s -> summary(s, labels.get(s.problemId()))).toList();
    }

    public SessionSummary summary(SessionState s) {
        return summary(s, catalog.label(s.problemId()));
    }

    private static SessionSummary summary(SessionState s, ProblemLabel label) {
        return new SessionSummary(s.id(), label == null ? "Unknown problem" : label.title(), s.difficulty(),
                label == null ? List.of() : label.tags(), s.language(), s.phase(), s.startedAt(), s.endsAt(),
                s.endedAt(), s.evaluationStatus(), s.finalVerdict());
    }
}
