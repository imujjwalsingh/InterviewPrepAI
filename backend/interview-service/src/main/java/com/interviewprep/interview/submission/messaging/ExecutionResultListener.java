package com.interviewprep.interview.submission.messaging;

import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionTopics;
import com.interviewprep.interview.submission.service.SubmissionService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Applies worker events. Idempotent: redelivered or duplicated events are no-ops (see SubmissionService). */
@Component
public class ExecutionResultListener {

    private final SubmissionService submissions;
    private final JsonMapper jsonMapper;

    public ExecutionResultListener(SubmissionService submissions, JsonMapper jsonMapper) {
        this.submissions = submissions;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = ExecutionTopics.RESULTS, groupId = "interview-service",
            concurrency = "${interviewprep.submission.result-consumers:3}")
    public void onEvent(String json) {
        submissions.apply(jsonMapper.readValue(json, ExecutionEvent.class));
    }
}
