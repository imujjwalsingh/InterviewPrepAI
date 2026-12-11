package com.interviewprep.interview.problem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.interview.support.AbstractIntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class ProblemBankIT extends AbstractIntegrationTest {

    @Test
    void seedsTheProblemBankAndExposesTopicsForTheSetupScreen() throws Exception {
        String admin = adminToken();
        MvcResult list = mockMvc.perform(as(admin, get("/api/admin/problems"))).andExpect(status().isOk()).andReturn();
        List<String> slugs = read(list, "$[*].slug");
        assertThat(slugs).hasSizeGreaterThanOrEqualTo(16).contains("pair-with-target-sum", "typo-distance");

        mockMvc.perform(as(newUser().token(), get("/api/coding-sessions/options")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.difficulties.length()").value(3))
                .andExpect(jsonPath("$.topics[?(@.topic == 'graphs')]").exists())
                .andExpect(jsonPath("$.languages[?(@.id == 'JAVA')].enabled").value(true));
    }

    @Test
    void adminCreatesAProblemAddsTestsAndValidatesItInTheSandbox() throws Exception {
        String admin = adminToken();
        Map<String, Object> problem = Map.ofEntries(
                Map.entry("slug", "sum-two-numbers-it"),
                Map.entry("title", "Sum Two Numbers"),
                Map.entry("statement", "Read two integers and print their sum."),
                Map.entry("constraints", "- |a|, |b| <= 10^9"),
                Map.entry("difficulty", "EASY"),
                Map.entry("tags", List.of("math")),
                Map.entry("timeLimitMs", 1000),
                Map.entry("memoryLimitMb", 128),
                Map.entry("comparatorType", "EXACT"),
                Map.entry("referenceSolution", "public class Main { public static void main(String[] a) {} }"),
                Map.entry("referenceApproach", "Add them using a 64-bit integer."),
                Map.entry("expectedTimeComplexity", "O(1)"),
                Map.entry("expectedSpaceComplexity", "O(1)"),
                Map.entry("hints", List.of("What type avoids overflow?", "Use long.", "Read, add, print.")),
                Map.entry("followUps", List.of("What about arbitrary precision?")),
                Map.entry("starterCode", Map.of("JAVA", "public class Main {}")),
                Map.entry("status", "PUBLISHED"));
        MvcResult created = mockMvc.perform(as(admin, post("/api/admin/problems")).content(json(problem)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.validationStatus").value("NOT_VALIDATED"))
                .andReturn();
        String id = read(created, "$.id");

        mockMvc.perform(as(admin, post("/api/admin/problems/" + id + "/validate")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("NO_TESTS"));

        mockMvc.perform(as(admin, post("/api/admin/problems/" + id + "/testcases"))
                        .content(json(Map.of("input", "1 2\n", "expectedOutput", "3\n", "sample", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNo").value(1));
        mockMvc.perform(as(admin, post("/api/admin/problems/" + id + "/testcases"))
                        .content(json(Map.of("input", "5 5\n", "expectedOutput", "10\n", "sample", false))))
                .andExpect(status().isCreated());

        mockMvc.perform(as(admin, post("/api/admin/problems/" + id + "/validate")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.submissionId").isNotEmpty());

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                mockMvc.perform(as(admin, get("/api/admin/problems/" + id)))
                        .andExpect(jsonPath("$.validationStatus").value("PASSED"))
                        .andExpect(jsonPath("$.testCount").value(2))
                        .andExpect(jsonPath("$.sampleCount").value(1)));
    }

    @Test
    void problemsNeedExactlyThreeHints() throws Exception {
        mockMvc.perform(as(adminToken(), post("/api/admin/problems")).content(json(Map.ofEntries(
                        Map.entry("slug", "bad"), Map.entry("title", "Bad"), Map.entry("statement", "s"),
                        Map.entry("difficulty", "EASY"), Map.entry("tags", List.of("math")),
                        Map.entry("timeLimitMs", 1000), Map.entry("memoryLimitMb", 128),
                        Map.entry("comparatorType", "EXACT"), Map.entry("referenceSolution", "x"),
                        Map.entry("referenceApproach", "y"), Map.entry("hints", List.of("only one")),
                        Map.entry("status", "DRAFT")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
