package com.interviewprep.interview.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.interview.submission.repository.SubmissionResultRepository;
import com.interviewprep.interview.support.AbstractIntegrationTest;
import com.interviewprep.interview.support.FakeWorkerConfiguration;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/** The whole interview through the public API: start → phases → run → submit → hint → end → evaluation → replay. */
class CodingSessionFlowIT extends AbstractIntegrationTest {

    private static final Duration WAIT = Duration.ofSeconds(20);
    private static final String CODE = "public class Main { public static void main(String[] a) { } }";

    @Autowired
    SubmissionResultRepository results;

    @Test
    void fullInterview() throws Exception {
        TestUser user = newUser();
        String token = user.token();

        // --- start: problem is visible, hidden data is not
        MvcResult started = mockMvc.perform(as(token, post("/api/coding-sessions"))
                        .content(json(Map.of("difficulty", "EASY", "topic", "Random", "language", "JAVA"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phase").value("INTRO"))
                .andExpect(jsonPath("$.problem.sampleTests.length()").value(2))
                .andExpect(jsonPath("$.problem.starterCode").isNotEmpty())
                .andReturn();
        String body = started.getResponse().getContentAsString();
        assertThat(body).doesNotContain("referenceSolution", "referenceApproach", "\"hints\"");
        String id = read(started, "$.id");
        String session = "/api/coding-sessions/" + id;

        // --- the interviewer introduces the problem
        awaitAiMessages(token, session, 1);

        // --- Run is not available before the approach discussion
        mockMvc.perform(as(token, post(session + "/run")).content(json(Map.of("code", CODE))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PHASE_NOT_ALLOWED"));

        // --- approach discussion
        mockMvc.perform(as(token, post(session + "/phase")).content(json(Map.of("targetPhase", "APPROACH"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("APPROACH"));
        awaitAiMessages(token, session, 2);
        mockMvc.perform(as(token, post(session + "/messages"))
                        .content(json(Map.of("content", "I'd use a hash map from value to index, O(n) time."))))
                .andExpect(status().isAccepted());
        awaitAiMessages(token, session, 3);

        // --- illegal transitions are rejected
        mockMvc.perform(as(token, post(session + "/phase")).content(json(Map.of("targetPhase", "INTRO"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_PHASE_TRANSITION"));

        // --- coding: Run against samples
        mockMvc.perform(as(token, post(session + "/phase")).content(json(Map.of("targetPhase", "CODING"))))
                .andExpect(jsonPath("$.phase").value("CODING"));
        String runId = read(mockMvc.perform(as(token, post(session + "/run")).content(json(Map.of("code", CODE))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andReturn(), "$.id");
        awaitSubmission(token, session, runId, "ACCEPTED");
        mockMvc.perform(as(token, get(session + "/submissions/" + runId)))
                .andExpect(jsonPath("$.type").value("RUN"))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.results[0].input").isNotEmpty())
                .andExpect(jsonPath("$.results[0].expectedOutput").isNotEmpty());

        // --- a wrong Submit: hidden test details never leak
        String wrongId = read(mockMvc.perform(as(token, post(session + "/submit"))
                        .content(json(Map.of("code", CODE + " // WRONG")))).andReturn(), "$.id");
        awaitSubmission(token, session, wrongId, "WRONG_ANSWER");
        MvcResult wrong = mockMvc.perform(as(token, get(session + "/submissions/" + wrongId))).andReturn();
        List<Map<String, Object>> hidden = read(wrong, "$.results[?(@.hidden == true)]");
        assertThat(hidden).isNotEmpty().allSatisfy(r -> {
            assertThat(r.get("input")).isNull();
            assertThat(r.get("expectedOutput")).isNull();
            assertThat(r.get("stdout")).isNull();
        });

        // --- a hint (level 1), delivered by the interviewer
        mockMvc.perform(as(token, post(session + "/hint")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.remaining").value(2));

        // --- an accepted Submit moves the interview to REVIEW automatically
        String okId = read(mockMvc.perform(as(token, post(session + "/submit"))
                .content(json(Map.of("code", CODE)))).andReturn(), "$.id");
        awaitSubmission(token, session, okId, "ACCEPTED");
        await().atMost(WAIT).untilAsserted(() -> mockMvc.perform(as(token, get(session)))
                .andExpect(jsonPath("$.phase").value("REVIEW"))
                .andExpect(jsonPath("$.hintsUsed").value(1))
                .andExpect(jsonPath("$.latestSubmission.id").value(okId)));

        // --- end → evaluation
        mockMvc.perform(as(token, post(session + "/end")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.phase").value("COMPLETED"))
                .andExpect(jsonPath("$.evaluationStatus").value("PENDING"));
        await().atMost(WAIT).untilAsserted(() -> mockMvc.perform(as(token, get(session + "/evaluation")))
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.scores.length()").value(6))
                .andExpect(jsonPath("$.scores[?(@.dimension == 'CORRECTNESS')].score").value(5))
                .andExpect(jsonPath("$.stats.accepted").value(true))
                .andExpect(jsonPath("$.stats.hintsUsed").value(1))
                .andExpect(jsonPath("$.verdict").isNotEmpty())
                .andExpect(jsonPath("$.generatedBy").value("heuristic")));

        // --- weak topics and replay
        mockMvc.perform(as(token, get("/api/me/weak-topics")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").isNumber());
        MvcResult replay = mockMvc.perform(as(token, get(session + "/replay"))).andExpect(status().isOk()).andReturn();
        List<String> kinds = read(replay, "$.events[*].kind");
        assertThat(kinds).contains("MESSAGE", "SNAPSHOT", "SUBMISSION", "HINT");

        // --- the session is over: no more runs
        mockMvc.perform(as(token, post(session + "/run")).content(json(Map.of("code", CODE))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_ACTIVE"));
    }

    @Test
    void startingANewInterviewClosesTheOneInProgress() throws Exception {
        String token = newUser().token();
        String first = startSession(token);
        String second = startSession(token);
        mockMvc.perform(as(token, get("/api/coding-sessions/" + first)))
                .andExpect(jsonPath("$.phase").value("ABANDONED"))
                .andExpect(jsonPath("$.endReason").value("REPLACED"));
        mockMvc.perform(as(token, get("/api/coding-sessions/active")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(second));
    }

    @Test
    void sessionsArePrivate() throws Exception {
        String owner = newUser().token();
        String id = startSession(owner);
        mockMvc.perform(as(newUser().token(), get("/api/coding-sessions/" + id)))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateResultDeliveryIsIdempotent() throws Exception {
        String token = newUser().token();
        String id = startSession(token);
        String session = "/api/coding-sessions/" + id;
        mockMvc.perform(as(token, post(session + "/phase")).content(json(Map.of("targetPhase", "CODING"))));
        FakeWorkerConfiguration.duplicateResults.set(true);
        try {
            String submissionId = read(mockMvc.perform(as(token, post(session + "/submit"))
                    .content(json(Map.of("code", CODE)))).andReturn(), "$.id");
            awaitSubmission(token, session, submissionId, "ACCEPTED");
            MvcResult view = mockMvc.perform(as(token, get(session + "/submissions/" + submissionId))).andReturn();
            int total = read(view, "$.totalCount");
            Thread.sleep(1500); // give the duplicate time to arrive and be ignored
            assertThat(results.findBySubmissionIdOrderByOrderNoAsc(UUID.fromString(submissionId))).hasSize(total);
        } finally {
            FakeWorkerConfiguration.duplicateResults.set(false);
        }
    }

    @Test
    void compileErrorsAreReported() throws Exception {
        String token = newUser().token();
        String session = "/api/coding-sessions/" + startSession(token);
        mockMvc.perform(as(token, post(session + "/phase")).content(json(Map.of("targetPhase", "CODING"))));
        String runId = read(mockMvc.perform(as(token, post(session + "/run"))
                .content(json(Map.of("code", "NOCOMPILE")))).andReturn(), "$.id");
        awaitSubmission(token, session, runId, "COMPILATION_ERROR");
        mockMvc.perform(as(token, get(session + "/submissions/" + runId)))
                .andExpect(jsonPath("$.compileOutput").value("Line 1: error: ';' expected"))
                .andExpect(jsonPath("$.passedCount").value(0));
    }

    private String startSession(String token) throws Exception {
        return read(mockMvc.perform(as(token, post("/api/coding-sessions"))
                        .content(json(Map.of("difficulty", "MEDIUM", "language", "JAVA"))))
                .andExpect(status().isCreated())
                .andReturn(), "$.id");
    }

    private void awaitAiMessages(String token, String session, int count) {
        await().atMost(WAIT).untilAsserted(() -> {
            List<String> roles = read(mockMvc.perform(as(token, get(session))).andReturn(), "$.messages[*].role");
            assertThat(roles.stream().filter("AI"::equals).count()).isGreaterThanOrEqualTo(count);
        });
    }

    private void awaitSubmission(String token, String session, String submissionId, String verdict) {
        await().atMost(WAIT).untilAsserted(() -> mockMvc.perform(as(token, get(session + "/submissions/" + submissionId)))
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.overallVerdict").value(verdict)));
    }
}
