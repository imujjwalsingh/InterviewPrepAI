package com.interviewprep.worker.execution;

import java.util.concurrent.Semaphore;

/**
 * Caps concurrently running containers on this host, independently of how many Kafka consumer threads exist.
 * Fair, so long-waiting executions aren't starved.
 */
public class ExecutionSlots {

    private final Semaphore semaphore;

    public ExecutionSlots(int permits) {
        this.semaphore = new Semaphore(permits, true);
    }

    public void acquire() {
        try {
            semaphore.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for an execution slot", e);
        }
    }

    public void release() {
        semaphore.release();
    }

    public int available() {
        return semaphore.availablePermits();
    }
}
