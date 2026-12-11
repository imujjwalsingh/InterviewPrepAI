package com.interviewprep.worker.sandbox;

/** Infrastructure failure (Docker unreachable, image missing...). Never caused by the candidate's code. */
public class SandboxException extends RuntimeException {

    public SandboxException(String message) {
        super(message);
    }

    public SandboxException(String message, Throwable cause) {
        super(message, cause);
    }
}
