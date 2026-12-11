package com.interviewprep.worker.sandbox;

import com.interviewprep.worker.config.WorkerProperties;
import java.time.Clock;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Safety net for leaked containers. Normally a container is removed in a finally block, and if the worker dies it
 * stops itself when its {@code sleep <ttl>} ends ({@code --rm}). This removes anything labelled as a sandbox whose
 * expiry passed more than a grace period ago (e.g. a daemon restart left it in "created" state).
 */
@Component
public class SandboxReaper {

    private static final Logger log = LoggerFactory.getLogger(SandboxReaper.class);
    private static final long GRACE_SECONDS = 30;
    private static final Pattern NAMES = Pattern.compile("\"Names\":\"([^\"]+)\"");
    private static final Pattern EXPIRES = Pattern.compile(Pattern.quote(SandboxSpec.EXPIRES_LABEL) + "=(\\d+)");

    private final DockerCliRuntime runtime;
    private final Clock clock;
    private final String docker;

    public SandboxReaper(DockerCliRuntime runtime, Clock clock, WorkerProperties properties) {
        this.runtime = runtime;
        this.clock = clock;
        this.docker = properties.dockerBinary();
    }

    @Scheduled(initialDelayString = "PT10S", fixedDelayString = "PT60S")
    public void reap() {
        ProcessResult result;
        try {
            result = runtime.cli(DockerCommands.listSandboxes(docker), Duration.ofSeconds(15));
        } catch (RuntimeException e) {
            log.debug("Reaper skipped: {}", e.getMessage());
            return;
        }
        if (!result.succeeded()) {
            return;
        }
        long now = clock.instant().getEpochSecond();
        for (String line : result.stdout().split("\\R")) {
            Matcher name = NAMES.matcher(line);
            Matcher expires = EXPIRES.matcher(line);
            if (name.find() && expires.find() && Long.parseLong(expires.group(1)) + GRACE_SECONDS < now) {
                log.warn("Reaping expired sandbox container {}", name.group(1));
                runtime.remove(name.group(1));
            }
        }
    }
}
