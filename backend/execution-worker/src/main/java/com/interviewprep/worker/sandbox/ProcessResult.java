package com.interviewprep.worker.sandbox;

/**
 * Raw outcome of one external process (a docker CLI invocation).
 *
 * @param exitCode       -1 when the process had to be killed
 * @param timedOut       the worker-side deadline expired and the process was destroyed
 * @param stdoutOverflow stdout exceeded its cap and the process was destroyed early
 */
public record ProcessResult(
        int exitCode,
        String stdout,
        boolean stdoutOverflow,
        String stderr,
        boolean stderrOverflow,
        boolean timedOut,
        long elapsedMs) {

    public boolean succeeded() {
        return !timedOut && !stdoutOverflow && exitCode == 0;
    }
}
