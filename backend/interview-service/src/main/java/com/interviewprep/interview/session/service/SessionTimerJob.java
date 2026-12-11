package com.interviewprep.interview.session.service;

import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.realtime.SessionEventType;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drives time: 15- and 5-minute warnings, then expiry. Safe with several app instances: each warning is a
 * compare-and-set on its flag and expiry is a compare-and-set on the phase, so exactly one instance acts.
 */
@Component
public class SessionTimerJob {

    private static final Logger log = LoggerFactory.getLogger(SessionTimerJob.class);
    private static final int[] MILESTONES = {15, 5};

    private final SessionService sessions;
    private final SessionEventPublisher realtime;
    private final ApplicationEventPublisher events;
    private final SessionProperties properties;

    public SessionTimerJob(SessionService sessions, SessionEventPublisher realtime, ApplicationEventPublisher events,
            SessionProperties properties) {
        this.sessions = sessions;
        this.realtime = realtime;
        this.events = events;
        this.properties = properties;
    }

    @Scheduled(initialDelayString = "PT15S", fixedDelayString = "${interviewprep.session.timer-interval:PT10S}")
    public void tick() {
        Instant now = sessions.now();
        for (SessionState session : sessions.allActive()) {
            try {
                handle(session, now);
            } catch (RuntimeException e) {
                log.warn("Timer tick failed for session {}: {}", session.id(), e.getMessage());
            }
        }
    }

    private void handle(SessionState session, Instant now) {
        if (now.isAfter(session.endsAt().plus(properties.expiryGrace()))) {
            log.info("Session {} reached its time limit", session.id());
            sessions.expire(session.id());
            return;
        }
        long secondsLeft = java.time.Duration.between(now, session.endsAt()).getSeconds();
        for (int milestone : MILESTONES) {
            boolean alreadyWarned = milestone == 15 ? session.warned15() : session.warned5();
            if (!alreadyWarned && secondsLeft <= milestone * 60L && sessions.markWarned(session.id(), milestone)) {
                int minutesLeft = (int) Math.max(0, Math.ceil(secondsLeft / 60.0));
                realtime.publish(session.id(), SessionEventType.TIMER_WARNING,
                        Map.of("minutesLeft", minutesLeft, "endsAt", session.endsAt()));
                events.publishEvent(new SessionEvents.TimeMilestone(session.id(), milestone));
                return; // one milestone per tick: a long-idle 45-min session doesn't get both at once
            }
        }
    }
}
