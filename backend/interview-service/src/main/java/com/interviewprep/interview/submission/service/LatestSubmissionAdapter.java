package com.interviewprep.interview.submission.service;

import com.interviewprep.interview.session.service.LatestSubmissionProvider;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Implements the session module's port so GET /coding-sessions/{id} includes the latest result. */
@Component
public class LatestSubmissionAdapter implements LatestSubmissionProvider {

    private final SubmissionService submissions;

    public LatestSubmissionAdapter(SubmissionService submissions) {
        this.submissions = submissions;
    }

    @Override
    public Optional<Object> latestView(UUID sessionId) {
        return submissions.latest(sessionId).map(view -> view);
    }
}
