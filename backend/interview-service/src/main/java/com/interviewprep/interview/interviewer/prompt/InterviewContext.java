package com.interviewprep.interview.interviewer.prompt;

import com.interviewprep.interview.problem.service.ProblemModels.InterviewerBrief;
import com.interviewprep.interview.session.domain.MessageRole;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionRecord;
import java.util.List;

/**
 * Everything one interviewer turn is based on. Rebuilt from the database for every turn, so the interviewer is
 * stateless: any instance can serve any session, and a restart loses nothing.
 *
 * @param conversationSummary rolling summary of lines older than {@code recentMessages}
 * @param code                latest code, truncated for the prompt
 * @param codeDiff            e.g. "+12/-3 lines" since the interviewer last spoke; null if unknown
 */
public record InterviewContext(
        SessionState session,
        InterviewerBrief problem,
        String conversationSummary,
        List<MessageView> recentMessages,
        List<MessageView> allMessages,
        String code,
        String codeDiff,
        List<SubmissionRecord> submissions,
        long minutesElapsed,
        long minutesLeft) {

    public Phase phase() {
        return session.phase();
    }

    /** How many times the interviewer has spoken in a phase (drives the scripted interviewer's review sequence). */
    public long aiMessagesIn(Phase phase) {
        return allMessages.stream().filter(m -> m.role() == MessageRole.AI && m.phase() == phase).count();
    }

    public long userMessagesIn(Phase phase) {
        return allMessages.stream().filter(m -> m.role() == MessageRole.USER && m.phase() == phase).count();
    }
}
