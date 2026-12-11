package com.interviewprep.worker.messaging;

import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.ExecutionTopics;
import com.interviewprep.worker.execution.ExecutionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * One request per poll; the listener thread blocks for the whole execution. Kafka is therefore the queue: nothing is
 * buffered in memory, and the offset is committed only after the result is published (at-least-once). If the worker
 * dies mid-run, the request is redelivered to another worker.
 */
@Component
public class ExecutionRequestListener {

    private static final Logger log = LoggerFactory.getLogger(ExecutionRequestListener.class);

    private final ExecutionService executionService;
    private final ExecutionEventPublisher publisher;
    private final JsonMapper jsonMapper;

    public ExecutionRequestListener(ExecutionService executionService, ExecutionEventPublisher publisher,
            JsonMapper jsonMapper) {
        this.executionService = executionService;
        this.publisher = publisher;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = ExecutionTopics.REQUESTS, groupId = "execution-workers",
            concurrency = "${worker.consumer-concurrency:2}")
    public void onRequest(String json) {
        ExecutionRequest request = jsonMapper.readValue(json, ExecutionRequest.class);
        if (request.executionId() == null || request.language() == null || request.sourceCode() == null) {
            throw new IllegalArgumentException("Malformed execution request");
        }
        log.debug("Received execution {} ({})", request.executionId(), request.purpose());
        executionService.execute(request, publisher::publishQuietly)
                .ifPresent(publisher::publishAndWait);
    }
}
