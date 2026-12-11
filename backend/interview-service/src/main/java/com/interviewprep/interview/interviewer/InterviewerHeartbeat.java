package com.interviewprep.interview.interviewer;

import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Silence produces no events, so idleness has to be polled: every 30 s, check coding sessions for "no meaningful
 * progress" (the policy and a Redis claim make this safe and quiet).
 */
@Component
public class InterviewerHeartbeat {

    private final SessionService sessions;
    private final InterviewerService interviewer;

    public InterviewerHeartbeat(SessionService sessions, InterviewerService interviewer) {
        this.sessions = sessions;
        this.interviewer = interviewer;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "${interviewprep.interviewer.heartbeat:PT30S}")
    public void beat() {
        for (SessionState session : sessions.allActive()) {
            if (session.phase() == Phase.CODING) {
                interviewer.checkIdle(session);
            }
        }
    }
}
