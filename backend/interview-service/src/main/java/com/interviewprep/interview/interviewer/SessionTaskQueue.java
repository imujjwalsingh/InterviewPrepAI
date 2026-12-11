package com.interviewprep.interview.interviewer;

import com.interviewprep.interview.common.config.AsyncConfig;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Runs interviewer work for a session strictly one task at a time, in submission order, off the request thread.
 * Different sessions run in parallel (virtual threads). This is why the AI never talks over itself: a user message that
 * arrives while a reply is streaming is answered after that reply finishes, with the reply in its context.
 */
@Component
public class SessionTaskQueue {

    private static final Logger log = LoggerFactory.getLogger(SessionTaskQueue.class);

    private final ConcurrentHashMap<UUID, CompletableFuture<Void>> tails = new ConcurrentHashMap<>();
    private final ExecutorService executor;

    public SessionTaskQueue(@Qualifier(AsyncConfig.BACKGROUND_EXECUTOR) ExecutorService executor) {
        this.executor = executor;
    }

    public CompletableFuture<Void> submit(UUID sessionId, Runnable task) {
        CompletableFuture<Void> next = tails.compute(sessionId, (id, tail) -> {
            CompletableFuture<Void> previous = tail == null ? CompletableFuture.completedFuture(null) : tail;
            return previous.handle((ok, error) -> null).thenRunAsync(() -> runSafely(sessionId, task), executor);
        });
        next.whenComplete((ok, error) -> tails.remove(sessionId, next)); // drop the entry once the queue drains
        return next;
    }

    private static void runSafely(UUID sessionId, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            log.error("Interviewer task failed for session {}", sessionId, e);
        }
    }
}
