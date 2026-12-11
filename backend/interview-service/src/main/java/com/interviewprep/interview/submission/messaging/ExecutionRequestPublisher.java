package com.interviewprep.interview.submission.messaging;

import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.ExecutionTopics;
import java.util.concurrent.CompletableFuture;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends execution jobs to the workers. Keyed by executionId so partitions spread evenly. The caller decides what a
 * failed send means (the submission is marked FAILED and can be retried).
 */
@Component
public class ExecutionRequestPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    public ExecutionRequestPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper jsonMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
    }

    public CompletableFuture<?> publish(ExecutionRequest request) {
        try {
            return kafkaTemplate.send(ExecutionTopics.REQUESTS, request.executionId().toString(),
                    jsonMapper.writeValueAsString(request));
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }
}
