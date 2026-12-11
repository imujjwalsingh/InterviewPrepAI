package com.interviewprep.interview.realtime;

import java.util.UUID;

/**
 * Port: "may this user see this session's events?". Implemented by the session module, so realtime doesn't depend on
 * it (dependency inversion keeps the module graph acyclic).
 */
public interface SessionAccessChecker {

    boolean canAccess(UUID userId, UUID sessionId);
}
