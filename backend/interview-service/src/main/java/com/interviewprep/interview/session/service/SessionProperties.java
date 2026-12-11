package com.interviewprep.interview.session.service;

import com.interviewprep.contract.Language;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param languages     languages offered on the setup screen (must have a sandbox image on the workers)
 * @param maxCodeBytes  upper bound for code in Run/Submit/snapshots
 * @param expiryGrace   how long after ends_at a session is closed by the timer (lets an in-flight Submit land)
 */
@ConfigurationProperties("interviewprep.session")
public record SessionProperties(int durationMin, int maxCodeBytes, List<Language> languages, Duration expiryGrace,
        int maxMessageChars) {
}
