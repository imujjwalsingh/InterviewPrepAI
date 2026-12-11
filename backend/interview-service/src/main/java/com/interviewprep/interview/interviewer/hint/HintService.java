package com.interviewprep.interview.interviewer.hint;

import com.interviewprep.interview.common.error.ConflictException;
import com.interviewprep.interview.interviewer.AiTurnRunner;
import com.interviewprep.interview.interviewer.SessionTaskQueue;
import com.interviewprep.interview.interviewer.prompt.ActionInput;
import com.interviewprep.interview.interviewer.prompt.InterviewerAction;
import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.realtime.SessionEventType;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Hands out the next hint level. The content comes from the problem's authored ladder (so quality and "how much is
 * revealed" are controlled), and the interviewer phrases it in context, streamed into the chat like any other reply.
 */
@Service
public class HintService {

    private final SessionService sessions;
    private final ProblemCatalogService catalog;
    private final SessionTaskQueue queue;
    private final AiTurnRunner turns;
    private final SessionEventPublisher realtime;

    public HintService(SessionService sessions, ProblemCatalogService catalog, SessionTaskQueue queue,
            AiTurnRunner turns, SessionEventPublisher realtime) {
        this.sessions = sessions;
        this.catalog = catalog;
        this.queue = queue;
        this.turns = turns;
        this.realtime = realtime;
    }

    public HintView requestHint(UUID userId, UUID sessionId) {
        SessionState session = sessions.activeState(userId, sessionId);
        if (session.phase() == Phase.INTRO) {
            throw new ConflictException("PHASE_NOT_ALLOWED", "Read the problem and share your first thoughts before asking for a hint");
        }
        int level = HintPolicy.nextLevel(session.hintsUsed());
        String content = catalog.brief(session.problemId()).hints().get(level - 1);
        if (!sessions.recordHint(sessionId, level, content)) {
            throw new ConflictException("HINT_IN_PROGRESS", "A hint was just given. Reload to see it.");
        }
        int remaining = HintPolicy.MAX_LEVEL - level;
        realtime.publish(sessionId, SessionEventType.HINT_USED,
                Map.of("level", level, "hintsUsed", level, "remaining", remaining));
        queue.submit(sessionId, () -> turns.speak(sessionId, InterviewerAction.HINT, ActionInput.hint(level, content)));
        return new HintView(level, content, level, remaining);
    }

    public record HintView(int level, String content, int hintsUsed, int remaining) {
    }
}
