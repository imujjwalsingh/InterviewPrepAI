package com.interviewprep.interview.problem.web.dto;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.Language;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.problem.domain.Problem;
import com.interviewprep.interview.problem.domain.ProblemStatus;
import com.interviewprep.interview.problem.domain.TestCase;
import com.interviewprep.interview.problem.domain.ValidationStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ProblemAdminDtos {

    private ProblemAdminDtos() {
    }

    public record ProblemUpsertRequest(
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 100) String slug,
            @NotBlank @Size(max = 200) String title,
            @NotBlank String statement,
            String constraints,
            @NotNull Difficulty difficulty,
            @NotEmpty @Size(max = 5) List<@NotBlank @Size(max = 50) String> tags,
            @Min(200) @Max(10_000) int timeLimitMs,
            @Min(32) @Max(1024) int memoryLimitMb,
            @NotNull ComparatorType comparatorType,
            @NotBlank String referenceSolution,
            @NotBlank String referenceApproach,
            @Size(max = 50) String expectedTimeComplexity,
            @Size(max = 50) String expectedSpaceComplexity,
            @NotNull @Size(min = 3, max = 3) List<@NotBlank String> hints,
            List<@NotBlank String> followUps,
            Map<Language, String> starterCode,
            @NotNull ProblemStatus status) {

        public Problem.Definition toDefinition() {
            return new Problem.Definition(slug, title, statement, constraints, difficulty, tags, timeLimitMs,
                    memoryLimitMb, comparatorType, referenceSolution, referenceApproach, expectedTimeComplexity,
                    expectedSpaceComplexity, hints, followUps == null ? List.of() : followUps, status);
        }
    }

    public record ProblemAdminSummary(UUID id, String slug, String title, Difficulty difficulty, List<String> tags,
            ProblemStatus status, ValidationStatus validationStatus, long testCount, long sampleCount) {
    }

    public record ProblemAdminView(
            UUID id, String slug, String title, String statement, String constraints, Difficulty difficulty,
            List<String> tags, int timeLimitMs, int memoryLimitMb, ComparatorType comparatorType,
            String referenceSolution, String referenceApproach, String expectedTimeComplexity,
            String expectedSpaceComplexity, List<String> hints, List<String> followUps, Map<Language, String> starterCode,
            ProblemStatus status, ValidationStatus validationStatus, String validationMessage, Instant validatedAt,
            long testCount, long sampleCount) {

        public static ProblemAdminView from(Problem p, Map<Language, String> starter, long[] counts) {
            return new ProblemAdminView(p.getId(), p.getSlug(), p.getTitle(), p.getStatement(), p.getConstraints(),
                    p.getDifficulty(), p.getTags(), p.getTimeLimitMs(), p.getMemoryLimitMb(), p.getComparatorType(),
                    p.getReferenceSolution(), p.getReferenceApproach(), p.getExpectedTimeComplexity(),
                    p.getExpectedSpaceComplexity(), p.getHints(), p.getFollowUps(), starter, p.getStatus(),
                    p.getValidationStatus(), p.getValidationMessage(), p.getValidatedAt(), counts[0], counts[1]);
        }
    }

    public record TestCaseUpsertRequest(@NotNull String input, @NotNull String expectedOutput, boolean sample,
            @Min(1) Integer orderNo) {
    }

    public record TestCaseView(UUID id, int orderNo, String input, String expectedOutput, boolean sample) {

        public static TestCaseView from(TestCase t) {
            return new TestCaseView(t.getId(), t.getOrderNo(), t.getInput(), t.getExpectedOutput(), t.isSample());
        }
    }
}
