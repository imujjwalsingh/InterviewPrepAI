package com.interviewprep.worker.messaging;

import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionTopics;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ExecutionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ExecutionEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    public ExecutionEventPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper jsonMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
    }

    /** Progress events are best effort: losing a RUNNING event only delays a spinner. */
    public void publishQuietly(ExecutionEvent event) {
        kafkaTemplate.send(ExecutionTopics.RESULTS, event.executionId().toString(), jsonMapper.writeValueAsString(event))
                .whenComplete((ok, error) -> {
                    if (error != null) {
                        log.warn("Could not publish {} event for {}: {}", event.type(), event.executionId(),
                                error.getMessage());
                    }
                });
    }

    /**
     * The final result must be durable before the request's offset is committed; otherwise a crash right after
     * the commit would lose it. Throws so the listener's error handler retries.
     */
    public void publishAndWait(ExecutionEvent event) {
        try {
            kafkaTemplate.send(ExecutionTopics.RESULTS, event.executionId().toString(),
                    jsonMapper.writeValueAsString(event)).get(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing result", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Could not publish result for " + event.executionId(), e);
        }
    }
}
