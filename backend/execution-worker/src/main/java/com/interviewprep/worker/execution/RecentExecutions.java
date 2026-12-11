package com.interviewprep.worker.execution;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bounded LRU of execution ids this instance has accepted, to skip duplicate deliveries cheaply. Duplicates that reach
 * a different instance still execute; that is harmless because interview-service applies results idempotently.
 */
public class RecentExecutions {

    private final Map<UUID, Boolean> seen;

    public RecentExecutions(int capacity) {
        this.seen = new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<UUID, Boolean> eldest) {
                return size() > capacity;
            }
        };
    }

    /** @return true the first time an id is seen */
    public synchronized boolean markIfNew(UUID executionId) {
        return seen.putIfAbsent(executionId, Boolean.TRUE) == null;
    }

    public synchronized void forget(UUID executionId) {
        seen.remove(executionId);
    }
}
