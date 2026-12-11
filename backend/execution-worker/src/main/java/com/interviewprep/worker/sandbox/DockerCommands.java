package com.interviewprep.worker.sandbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds docker CLI argument vectors. Kept separate (and pure) so a unit test can assert that every security flag is
 * present: removing {@code --network none} by accident fails the build instead of shipping.
 *
 * <p>Arguments are passed as an argv list straight to the process (no shell), and user data never appears in
 * argv: code and test input go over stdin.
 */
public final class DockerCommands {

    public static final String HOLD_SCRIPT = "/opt/sandbox/hold.sh";

    private DockerCommands() {
    }

    public static List<String> run(String docker, SandboxSpec spec) {
        List<String> cmd = new ArrayList<>(List.of(docker, "run",
                "--detach",
                "--rm",                                   // removed automatically once PID 1 exits
                "--name", spec.name(),
                "--label", SandboxSpec.LABEL + "=true",
                "--label", SandboxSpec.EXPIRES_LABEL + "=" + spec.expiresAtEpoch(),
                // --- isolation ---
                "--network", "none",                      // no network at all, only loopback
                "--read-only",                            // root filesystem is immutable
                "--tmpfs", SandboxSpec.WORKDIR + ":rw,nosuid,nodev,noexec,size=" + spec.workdirTmpfsMb()
                        + "m,uid=1000,gid=1000,mode=0700",
                "--tmpfs", "/tmp:rw,nosuid,nodev,noexec,size=" + spec.tmpTmpfsMb() + "m,uid=1000,gid=1000,mode=1777",
                "--user", SandboxSpec.SANDBOX_USER,       // never root
                "--cap-drop", "ALL",
                "--security-opt", "no-new-privileges",
                // --- resources ---
                "--memory", spec.memoryMb() + "m",
                "--memory-swap", spec.memoryMb() + "m",   // equal to --memory => no swap
                "--cpus", String.format(Locale.ROOT, "%.2f", spec.cpus()),
                "--pids-limit", String.valueOf(spec.pidsLimit()),
                "--ulimit", "nofile=256:256",
                "--ulimit", "fsize=" + spec.maxFileSizeBytes() + ":" + spec.maxFileSizeBytes(),
                "--ulimit", "core=0",
                "--log-driver", "none",                   // PID 1 output is irrelevant; never fill the host's disk
                "--workdir", SandboxSpec.WORKDIR,
                spec.image(),
                // PID 1: a dead-man switch that also reaps orphans. Not `--init` + `sleep`: run.sh's `kill -9 -1`
                // would kill a non-init sleep and take the container down (see sandbox/hold.sh).
                HOLD_SCRIPT, String.valueOf(spec.ttlSeconds())));
        return List.copyOf(cmd);
    }

    public static List<String> exec(String docker, String container, boolean withStdin, List<String> command) {
        List<String> cmd = new ArrayList<>();
        cmd.add(docker);
        cmd.add("exec");
        if (withStdin) {
            cmd.add("--interactive");
        }
        cmd.add(container);
        cmd.addAll(command);
        return List.copyOf(cmd);
    }

    public static List<String> remove(String docker, String container) {
        return List.of(docker, "rm", "--force", container);
    }

    /** One JSON object per line; parsed by the reaper. No quotes in argv (Windows command-line quoting is fragile). */
    public static List<String> listSandboxes(String docker) {
        return List.of(docker, "ps", "--all", "--no-trunc", "--filter", "label=" + SandboxSpec.LABEL + "=true",
                "--format", "{{json .}}");
    }

    public static List<String> serverVersion(String docker) {
        return List.of(docker, "version", "--format", "{{.Server.Version}}");
    }

    public static List<String> imageExists(String docker, String image) {
        return List.of(docker, "image", "inspect", "--format", "{{.Id}}", image);
    }
}
