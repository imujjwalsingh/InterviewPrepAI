package com.interviewprep.worker.sandbox;

import java.io.IOException;
import java.io.OutputStream;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs an external command with stdin, bounded stdout/stderr capture and a hard deadline.
 *
 * <p>stdin is written and both output streams are drained on separate virtual threads. Doing any of these on the
 * calling thread can deadlock: a child that writes a lot before reading its input blocks on a full stdout pipe while
 * we block writing its stdin.
 *
 * <p>Note on {@code docker exec}: destroying the CLI client does NOT kill the process inside the container. The
 * in-container {@code timeout} and run.sh's {@code kill -9 -1} (and finally container removal) take care of that.
 */
public class ProcessRunner {

    private static final long JOIN_MILLIS = 2_000;

    public ProcessResult run(List<String> command, byte[] stdin, Duration timeout, int stdoutCap, boolean killOnStdoutOverflow,
            int stderrCap) {
        long start = System.nanoTime();
        Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new SandboxException("Could not start '" + command.getFirst() + "': " + e.getMessage(), e);
        }

        BoundedOutput out = new BoundedOutput(stdoutCap, killOnStdoutOverflow);
        BoundedOutput err = new BoundedOutput(stderrCap, false);
        Thread writer = Thread.ofVirtual().name("proc-stdin").start(() -> writeStdin(process, stdin));
        Thread outReader = Thread.ofVirtual().name("proc-stdout")
                .start(() -> out.drain(process.getInputStream(), process::destroyForcibly));
        Thread errReader = Thread.ofVirtual().name("proc-stderr")
                .start(() -> err.drain(process.getErrorStream(), process::destroyForcibly));

        boolean finished;
        try {
            finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor(JOIN_MILLIS, TimeUnit.MILLISECONDS);
            }
            outReader.join(JOIN_MILLIS);
            errReader.join(JOIN_MILLIS);
            writer.join(JOIN_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new SandboxException("Interrupted while waiting for '" + command.getFirst() + "'", e);
        }

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        boolean overflowKilled = out.overflowed() && killOnStdoutOverflow;
        int exit = finished && !overflowKilled ? process.exitValue() : -1;
        return new ProcessResult(exit, out.head(), out.overflowed(), err.text(), err.overflowed(), !finished, elapsedMs);
    }

    private static void writeStdin(Process process, byte[] stdin) {
        try (OutputStream os = process.getOutputStream()) {
            if (stdin != null && stdin.length > 0) {
                os.write(stdin);
            }
        } catch (IOException ignored) {
            // The program exited without reading all of its input (broken pipe). That's allowed.
        }
    }
}
