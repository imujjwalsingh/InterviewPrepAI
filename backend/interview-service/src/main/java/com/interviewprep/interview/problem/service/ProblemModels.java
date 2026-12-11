package com.interviewprep.interview.problem.service;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.Language;
import com.interviewprep.interview.problem.domain.Difficulty;
import java.util.List;
import java.util.UUID;

/**
 * Read models the problem module hands to other modules. Plain records: other modules never see the JPA entities,
 * and the type decides what may leak. CandidateProblemView has no hidden data; InterviewerBrief stays server-side.
 */
public final class ProblemModels {

    private ProblemModels() {
    }

    /** What the candidate may see. */
    public record CandidateProblemView(
            UUID id, String slug, String title, String statement, String constraints, Difficulty difficulty,
            List<String> tags, int timeLimitMs, int memoryLimitMb, List<SampleTest> sampleTests, String starterCode) {
    }

    public record SampleTest(UUID id, int orderNo, String input, String expectedOutput) {
    }

    /** What the AI interviewer is told, including the hidden reference approach. Never serialised to the browser. */
    public record InterviewerBrief(
            UUID id, String title, String statement, String constraints, Difficulty difficulty, List<String> tags,
            String referenceApproach, String expectedTimeComplexity, String expectedSpaceComplexity,
            List<String> hints, List<String> followUps) {
    }

    /** Everything needed to build an execution request. */
    public record ExecutionSpec(UUID problemId, int timeLimitMs, int memoryLimitMb, ComparatorType comparator,
            List<TestData> tests, String referenceSolution, Language referenceLanguage) {
    }

    public record TestData(UUID id, int orderNo, String input, String expectedOutput, boolean sample) {
    }

    public record ProblemLabel(UUID id, String title, Difficulty difficulty, List<String> tags) {
    }

    public record TopicCount(String topic, long count) {
    }
}
