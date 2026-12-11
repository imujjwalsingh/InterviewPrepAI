package com.interviewprep.interview.session.service;

import com.interviewprep.interview.realtime.SessionAccessChecker;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Implements the realtime module's port: only the owner may subscribe to a session's topic. */
@Component
public class SessionAccess implements SessionAccessChecker {

    private final SessionService sessionService;

    public SessionAccess(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    public boolean canAccess(UUID userId, UUID sessionId) {
        return sessionService.isOwner(userId, sessionId);
    }
}
