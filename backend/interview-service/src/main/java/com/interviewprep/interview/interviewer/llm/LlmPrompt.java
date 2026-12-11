package com.interviewprep.interview.interviewer.llm;

import com.interviewprep.interview.interviewer.prompt.ActionInput;
import com.interviewprep.interview.interviewer.prompt.InterviewContext;
import com.interviewprep.interview.interviewer.prompt.InterviewerAction;

/**
 * A rendered prompt plus the structured inputs it was rendered from. Real LLMs use {@code system}/{@code user}; the
 * scripted interviewer uses {@code action}/{@code context} directly, so offline mode stays coherent.
 *
 * @param action  null for non-conversational calls (summaries, evaluation)
 */
public record LlmPrompt(String system, String user, InterviewerAction action, InterviewContext context,
        ActionInput input) {

    public static LlmPrompt plain(String system, String user) {
        return new LlmPrompt(system, user, null, null, null);
    }

    public LlmPrompt withExtraSystemRule(String rule) {
        return new LlmPrompt(system + "\n\n" + rule, user, action, context, input);
    }
}
