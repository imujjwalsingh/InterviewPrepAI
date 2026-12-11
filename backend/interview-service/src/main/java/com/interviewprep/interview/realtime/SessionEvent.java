package com.interviewprep.interview.realtime;

import java.time.Instant;

/** Envelope of every frame pushed to a session topic: {@code {type, payload, at}}. */
public record SessionEvent(SessionEventType type, Object payload, Instant at) {
}
