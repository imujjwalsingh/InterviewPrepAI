package com.interviewprep.interview.interviewer.prompt;

/**
 * Everything the interviewer can be asked to say, and why. Unsolicited actions (the interviewer speaks up on its own)
 * are subject to a cooldown; the others answer something the candidate did or a phase/time event.
 */
public enum InterviewerAction {
    INTRO(false),
    ANSWER(false),
    ASK_APPROACH(false),
    START_CODING(false),
    START_REVIEW(false),
    ACCEPTED(false),
    HINT(false),
    TIME_CHECK(false),
    WRAP_UP(false),
    IDLE_NUDGE(true),
    FAILURE_STREAK(true),
    WRONG_DIRECTION(true);

    private final boolean unsolicited;

    InterviewerAction(boolean unsolicited) {
        this.unsolicited = unsolicited;
    }

    public boolean unsolicited() {
        return unsolicited;
    }
}
