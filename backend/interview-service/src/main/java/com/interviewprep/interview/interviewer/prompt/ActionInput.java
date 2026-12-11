package com.interviewprep.interview.interviewer.prompt;

import com.interviewprep.contract.Verdict;

/**
 * Parameters of one interviewer action. Only the fields relevant to the action are set.
 *
 * @param userMessage  ANSWER: what the candidate said
 * @param hintLevel    HINT: 1..3
 * @param hintText     HINT: the authored ladder entry to deliver
 * @param verdict      FAILURE_STREAK: the repeated verdict
 * @param count        FAILURE_STREAK: streak length; IDLE_NUDGE: idle minutes; TIME_CHECK: minutes left
 * @param concern      WRONG_DIRECTION: what the direction check flagged
 * @param reason       WRAP_UP: why the session ended
 */
public record ActionInput(String userMessage, int hintLevel, String hintText, Verdict verdict, int count,
        String concern, String reason) {

    public static ActionInput none() {
        return new ActionInput(null, 0, null, null, 0, null, null);
    }

    public static ActionInput message(String text) {
        return new ActionInput(text, 0, null, null, 0, null, null);
    }

    public static ActionInput hint(int level, String text) {
        return new ActionInput(null, level, text, null, 0, null, null);
    }

    public static ActionInput failures(Verdict verdict, int streak) {
        return new ActionInput(null, 0, null, verdict, streak, null, null);
    }

    public static ActionInput count(int count) {
        return new ActionInput(null, 0, null, null, count, null, null);
    }

    public static ActionInput concern(String concern) {
        return new ActionInput(null, 0, null, null, 0, concern, null);
    }

    public static ActionInput reason(String reason) {
        return new ActionInput(null, 0, null, null, 0, null, reason);
    }
}
