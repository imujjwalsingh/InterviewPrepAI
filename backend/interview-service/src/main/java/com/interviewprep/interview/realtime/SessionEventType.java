package com.interviewprep.interview.realtime;

/** Server → client event types on /topic/session/{id} (docs/LLD.md section 8). */
public enum SessionEventType {
    AI_MESSAGE_START,
    AI_MESSAGE_CHUNK,
    AI_MESSAGE_DONE,
    USER_MESSAGE,
    PHASE_CHANGED,
    SUBMISSION_STATUS,
    SUBMISSION_RESULT,
    HINT_USED,
    TIMER_WARNING,
    SESSION_ENDED,
    EVALUATION_READY,
    ERROR
}
