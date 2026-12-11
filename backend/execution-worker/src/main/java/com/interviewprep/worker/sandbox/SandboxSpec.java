package com.interviewprep.worker.sandbox;

import java.util.regex.Pattern;

/**
 * Everything needed to start one locked-down container.
 *
 * @param name           unique container name (sbx-&lt;executionId&gt;)
 * @param memoryMb       hard cgroup limit; swap is set to the same value, i.e. no swap
 * @param ttlSeconds     the container's PID-1 command is {@code sleep ttl}: a dead-man switch if the worker dies
 * @param expiresAtEpoch label read by {@link SandboxReaper} to clean up containers that outlived their TTL
 */
public record SandboxSpec(
        String name,
        String image,
        int memoryMb,
        double cpus,
        int pidsLimit,
        int workdirTmpfsMb,
        int tmpTmpfsMb,
        long maxFileSizeBytes,
        long ttlSeconds,
        long expiresAtEpoch) {

    public static final String LABEL = "interviewprep.sandbox";
    public static final String EXPIRES_LABEL = "interviewprep.expires-at";
    public static final String WORKDIR = "/sandbox";
    /** UID/GID of the unprivileged user baked into the sandbox images. */
    public static final String SANDBOX_USER = "1000:1000";

    private static final Pattern SAFE_NAME = Pattern.compile("[a-zA-Z0-9][a-zA-Z0-9_.-]{0,127}");

    public SandboxSpec {
        if (!SAFE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Unsafe container name: " + name);
        }
        if (memoryMb < 64 || pidsLimit < 1 || ttlSeconds < 1) {
            throw new IllegalArgumentException("Invalid sandbox limits");
        }
    }
}
