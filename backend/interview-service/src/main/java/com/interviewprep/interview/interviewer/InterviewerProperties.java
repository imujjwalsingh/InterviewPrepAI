package com.interviewprep.interview.interviewer;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param recentMessages     transcript lines sent verbatim; older ones are summarised
 * @param summarizeAfter     unsummarised lines that trigger a new summary
 * @param maxCodeChars       code is tail-truncated to this size in prompts
 * @param introDelay         gives a freshly loaded client time to subscribe before the intro streams
 * @param streamTimeout      hard cap on one streamed reply
 */
@ConfigurationProperties("interviewprep.interviewer")
public record InterviewerProperties(
        Duration idleNudgeAfter,
        Duration interventionCooldown,
        int failureStreak,
        Duration directionCheckInterval,
        int directionMinNewLines,
        int recentMessages,
        int summarizeAfter,
        int maxCodeChars,
        Duration introDelay,
        Duration streamTimeout) {
}
