package com.interviewprep.worker.sandbox;

import java.time.Duration;
import java.util.List;

/**
 * Port to whatever isolates the code. Today: the Docker CLI. Tomorrow: docker-java, gVisor ({@code --runtime=runsc})
 * or Firecracker, without touching the execution or judging logic. Tests use an in-memory fake.
 */
public interface ContainerRuntime {

    /** Starts a container and returns its name. */
    String start(SandboxSpec spec);

    /**
     * Runs a command inside the container.
     *
     * @param stdin                bytes to feed the command's stdin, or null for none
     * @param killOnStdoutOverflow destroy the exec as soon as stdout exceeds {@code stdoutCap}
     */
    ProcessResult exec(String container, List<String> command, byte[] stdin, Duration timeout, int stdoutCap,
            boolean killOnStdoutOverflow, int stderrCap);

    /** Force-removes the container. Never throws. */
    void remove(String container);
}
