package com.interviewprep.interview.submission.service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Safety net for lost work: a request that never reached Kafka, or a worker that died with no other worker to pick the
 * message up. Submissions stuck in QUEUED/RUNNING beyond the threshold become FAILED (retryable). If the real result
 * arrives later, it still replaces FAILED with DONE.
 */
@Component
public class SubmissionSweeper {

    private static final Logger log = LoggerFactory.getLogger(SubmissionSweeper.class);

    private final SubmissionService submissions;
    private final Duration stuckAfter;

    public SubmissionSweeper(SubmissionService submissions,
            @Value("${interviewprep.submission.stuck-after:PT3M}") Duration stuckAfter) {
        this.submissions = submissions;
        this.stuckAfter = stuckAfter;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "${interviewprep.submission.sweep-interval:PT30S}")
    public void sweep() {
        List<UUID> stuck = submissions.stuck(stuckAfter);
        for (UUID id : stuck) {
            log.warn("Submission {} got no result within {}; marking FAILED", id, stuckAfter);
            submissions.fail(id, "The code runner did not respond in time. Please retry.");
        }
    }
}
