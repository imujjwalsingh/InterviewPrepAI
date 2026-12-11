package com.interviewprep.interview.support;

import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.ExecutionTopics;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stands in for the execution worker over the real Kafka topics, so service ITs test the full message flow without
 * Docker-in-Docker. Behaviour is driven by the submitted code:
 * <ul>
 *   <li>contains "WRONG" → the first hidden test fails with WRONG_ANSWER (samples pass)</li>
 *   <li>contains "NOCOMPILE" → COMPILATION_ERROR</li>
 *   <li>otherwise every test is ACCEPTED (expected output echoed as stdout)</li>
 * </ul>
 * {@link #duplicateResults} sends each COMPLETED event twice to exercise idempotency.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FakeWorkerConfiguration {

    public static final AtomicBoolean duplicateResults = new AtomicBoolean(false);

    @Bean
    FakeWorker fakeWorker(KafkaTemplate<String, String> kafka, JsonMapper jsonMapper) {
        return new FakeWorker(kafka, jsonMapper);
    }

    public static class FakeWorker {

        private final KafkaTemplate<String, String> kafka;
        private final JsonMapper jsonMapper;

        FakeWorker(KafkaTemplate<String, String> kafka, JsonMapper jsonMapper) {
            this.kafka = kafka;
            this.jsonMapper = jsonMapper;
        }

        @KafkaListener(topics = ExecutionTopics.REQUESTS, groupId = "fake-worker")
        public void onRequest(String json) throws Exception {
            ExecutionRequest request = jsonMapper.readValue(json, ExecutionRequest.class);
            send(ExecutionEvent.running(request, "fake-worker", Instant.now()));
            ExecutionEvent completed = complete(request);
            send(completed);
            if (duplicateResults.get()) {
                send(completed);
            }
        }

        private ExecutionEvent complete(ExecutionRequest request) {
            if (request.sourceCode().contains("NOCOMPILE")) {
                return ExecutionEvent.completed(request, Verdict.COMPILATION_ERROR, "Line 1: error: ';' expected",
                        List.of(), "fake-worker", Instant.now());
            }
            boolean wrong = request.sourceCode().contains("WRONG");
            boolean failed = false;
            List<TestResultPayload> results = new ArrayList<>();
            for (TestCasePayload t : request.testCases()) {
                Verdict v = wrong && t.hidden() && !failed ? Verdict.WRONG_ANSWER : Verdict.ACCEPTED;
                failed |= v != Verdict.ACCEPTED;
                results.add(new TestResultPayload(t.testCaseId(), t.orderNo(), t.hidden(), v, 120L, 40_000L,
                        t.hidden() ? null : t.expectedOutput(), t.hidden() ? null : "", null));
            }
            return ExecutionEvent.completed(request, failed ? Verdict.WRONG_ANSWER : Verdict.ACCEPTED, null, results,
                    "fake-worker", Instant.now());
        }

        private void send(ExecutionEvent event) throws Exception {
            kafka.send(ExecutionTopics.RESULTS, event.executionId().toString(), jsonMapper.writeValueAsString(event))
                    .get();
        }
    }
}
