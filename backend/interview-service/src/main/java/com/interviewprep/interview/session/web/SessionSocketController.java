package com.interviewprep.interview.session.web;

import com.interviewprep.interview.common.error.ApiException;
import com.interviewprep.interview.common.error.RateLimitExceededException;
import com.interviewprep.interview.common.ratelimit.RateLimitProperties;
import com.interviewprep.interview.common.ratelimit.RedisRateLimiter;
import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionService;
import java.security.Principal;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

/**
 * Client → server STOMP messages (docs/LLD.md section 8). Every handler re-checks ownership through SessionService,
 * exactly like the REST twins; errors go to the sender's /user/queue/errors.
 */
@Controller
public class SessionSocketController {

    private static final Logger log = LoggerFactory.getLogger(SessionSocketController.class);

    private final SessionService sessions;
    private final RedisRateLimiter rateLimiter;
    private final RateLimitProperties rateLimits;
    private final SessionEventPublisher realtime;

    public SessionSocketController(SessionService sessions, RedisRateLimiter rateLimiter,
            RateLimitProperties rateLimits, SessionEventPublisher realtime) {
        this.sessions = sessions;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
        this.realtime = realtime;
    }

    @MessageMapping("/session/{sessionId}/message")
    public void message(@DestinationVariable UUID sessionId, @Payload ContentPayload payload, Principal principal) {
        UUID userId = userId(principal);
        limit("chat", userId);
        sessions.postUserMessage(userId, sessionId, payload.content());
    }

    @MessageMapping("/session/{sessionId}/snapshot")
    public void snapshot(@DestinationVariable UUID sessionId, @Payload CodePayload payload, Principal principal) {
        UUID userId = userId(principal);
        limit("snapshot", userId);
        sessions.recordIdleSnapshot(userId, sessionId, payload.code());
    }

    @MessageMapping("/session/{sessionId}/phase")
    public void phase(@DestinationVariable UUID sessionId, @Payload PhasePayload payload, Principal principal) {
        sessions.changePhase(userId(principal), sessionId, payload.targetPhase());
    }

    @MessageExceptionHandler(ApiException.class)
    public void onApiError(ApiException e, Principal principal) {
        if (principal != null) {
            realtime.sendErrorToUser(principal.getName(), e.getCode(), e.getMessage());
        }
    }

    @MessageExceptionHandler(Exception.class)
    public void onError(Exception e, Principal principal) {
        log.warn("STOMP message failed: {}", e.getMessage());
        if (principal != null) {
            realtime.sendErrorToUser(principal.getName(), "BAD_MESSAGE", "That message could not be processed");
        }
    }

    private void limit(String policy, UUID userId) {
        RedisRateLimiter.Decision decision = rateLimiter.tryAcquire("rl:" + policy + ":user:" + userId,
                rateLimits.policy(policy));
        if (!decision.allowed()) {
            throw new RateLimitExceededException(decision.retryAfter());
        }
    }

    private static UUID userId(Principal principal) {
        return UUID.fromString(principal.getName());
    }

    public record ContentPayload(String content) {
    }

    public record CodePayload(String code) {
    }

    public record PhasePayload(Phase targetPhase) {
    }
}
