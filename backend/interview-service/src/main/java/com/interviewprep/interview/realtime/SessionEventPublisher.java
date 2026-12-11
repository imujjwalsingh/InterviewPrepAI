package com.interviewprep.interview.realtime;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Pushes events to a session's STOMP topic. Fire-and-forget: a client that is offline resynchronises from the REST
 * snapshot (GET /coding-sessions/{id}) when it reconnects, so a missed frame never loses state.
 */
@Component
public class SessionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(SessionEventPublisher.class);

    private final SimpMessagingTemplate messaging;
    private final Clock clock;

    public SessionEventPublisher(SimpMessagingTemplate messaging, Clock clock) {
        this.messaging = messaging;
        this.clock = clock;
    }

    public static String topic(UUID sessionId) {
        return "/topic/session/" + sessionId;
    }

    public void publish(UUID sessionId, SessionEventType type, Object payload) {
        try {
            messaging.convertAndSend(topic(sessionId), new SessionEvent(type, payload, clock.instant()));
        } catch (RuntimeException e) {
            log.warn("Could not push {} to session {}: {}", type, sessionId, e.getMessage());
        }
    }

    /** Errors for one user (e.g. a rate-limited chat message), delivered to /user/queue/errors. */
    public void sendErrorToUser(String principalName, String code, String message) {
        try {
            messaging.convertAndSendToUser(principalName, "/queue/errors", Map.of("code", code, "message", message));
        } catch (RuntimeException e) {
            log.warn("Could not send error to {}: {}", principalName, e.getMessage());
        }
    }
}
