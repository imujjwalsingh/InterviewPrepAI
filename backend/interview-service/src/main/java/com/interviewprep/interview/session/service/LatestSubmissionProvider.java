package com.interviewprep.interview.session.service;

import java.util.Optional;
import java.util.UUID;

/**
 * Port implemented by the submission module, so the session snapshot (GET /coding-sessions/{id}) can include the latest
 * Run/Submit result without the session module depending on the submission module. The view is opaque here: it is
 * only serialised.
 */
public interface LatestSubmissionProvider {

    Optional<Object> latestView(UUID sessionId);
}
