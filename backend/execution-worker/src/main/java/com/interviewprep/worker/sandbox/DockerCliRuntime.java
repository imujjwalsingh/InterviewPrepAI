package com.interviewprep.worker.sandbox;

import com.interviewprep.worker.config.WorkerProperties;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** {@link ContainerRuntime} backed by the docker CLI (works against a local daemon or a mounted socket). */
@Component
public class DockerCliRuntime implements ContainerRuntime {

    private static final Logger log = LoggerFactory.getLogger(DockerCliRuntime.class);
    private static final int CLI_OUTPUT_CAP = 64 * 1024;
    private static final Duration REMOVE_TIMEOUT = Duration.ofSeconds(20);

    private final ProcessRunner processRunner;
    private final String docker;
    private final Duration startTimeout;

    public DockerCliRuntime(ProcessRunner processRunner, WorkerProperties properties) {
        this.processRunner = processRunner;
        this.docker = properties.dockerBinary();
        this.startTimeout = properties.limits().startTimeout();
    }

    @Override
    public String start(SandboxSpec spec) {
        ProcessResult result = cli(DockerCommands.run(docker, spec), startTimeout);
        if (!result.succeeded()) {
            remove(spec.name()); // a half-created container may exist after a timeout
            throw new SandboxException("docker run failed (exit " + result.exitCode() + "): " + result.stderr().strip());
        }
        return spec.name();
    }

    @Override
    public ProcessResult exec(String container, List<String> command, byte[] stdin, Duration timeout, int stdoutCap,
            boolean killOnStdoutOverflow, int stderrCap) {
        return processRunner.run(DockerCommands.exec(docker, container, stdin != null, command), stdin, timeout,
                stdoutCap, killOnStdoutOverflow, stderrCap);
    }

    @Override
    public void remove(String container) {
        try {
            ProcessResult result = cli(DockerCommands.remove(docker, container), REMOVE_TIMEOUT);
            if (!result.succeeded() && !result.stderr().contains("No such container")) {
                log.warn("docker rm {} failed: {}", container, result.stderr().strip());
            }
        } catch (RuntimeException e) {
            // The container still dies on its own when its `sleep` TTL ends (--rm), and the reaper is a second net.
            log.warn("Could not remove container {}: {}", container, e.getMessage());
        }
    }

    /** True when the daemon answers. Used by the health indicator and startup checks. */
    public boolean daemonAvailable() {
        try {
            return cli(DockerCommands.serverVersion(docker), Duration.ofSeconds(10)).succeeded();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public boolean imageExists(String image) {
        try {
            return cli(DockerCommands.imageExists(docker, image), Duration.ofSeconds(10)).succeeded();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Runs a plain docker CLI command (not inside a container). */
    public ProcessResult cli(List<String> command, Duration timeout) {
        return processRunner.run(command, null, timeout, CLI_OUTPUT_CAP, false, CLI_OUTPUT_CAP);
    }
}
