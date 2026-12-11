package com.interviewprep.interview.problem.service;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.error.BadRequestException;
import com.interviewprep.interview.common.error.ConflictException;
import com.interviewprep.interview.common.error.NotFoundException;
import com.interviewprep.interview.problem.domain.Problem;
import com.interviewprep.interview.problem.domain.StarterCode;
import com.interviewprep.interview.problem.domain.TestCase;
import com.interviewprep.interview.problem.repository.ProblemRepository;
import com.interviewprep.interview.problem.repository.StarterCodeRepository;
import com.interviewprep.interview.problem.repository.TestCaseRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Write side of the problem bank (admin API and seeder). */
@Service
@Transactional
public class ProblemAdminService {

    /** Bounds the size of execution requests (tests travel inline in Kafka messages). */
    static final int MAX_TEST_BYTES = 1_000_000;
    static final int MAX_TOTAL_TEST_BYTES = 6_000_000;

    private final ProblemRepository problems;
    private final TestCaseRepository testCases;
    private final StarterCodeRepository starterCodes;
    private final Clock clock;

    public ProblemAdminService(ProblemRepository problems, TestCaseRepository testCases,
            StarterCodeRepository starterCodes, Clock clock) {
        this.problems = problems;
        this.testCases = testCases;
        this.starterCodes = starterCodes;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Problem> list() {
        return problems.findAllByOrderByDifficultyAscTitleAsc();
    }

    @Transactional(readOnly = true)
    public Problem get(UUID id) {
        return problems.findById(id).orElseThrow(() -> new NotFoundException("Problem", id));
    }

    @Transactional(readOnly = true)
    public Map<Language, String> starterCode(UUID problemId) {
        Map<Language, String> result = new java.util.EnumMap<>(Language.class);
        starterCodes.findByProblemId(problemId).forEach(s -> result.put(s.getLanguage(), s.getCode()));
        return result;
    }

    @Transactional(readOnly = true)
    public List<TestCase> testCases(UUID problemId) {
        get(problemId);
        return testCases.findByProblemIdOrderByOrderNo(problemId);
    }

    @Transactional(readOnly = true)
    public long[] testCounts(UUID problemId) {
        return new long[] {testCases.countByProblemId(problemId), testCases.countByProblemIdAndSampleTrue(problemId)};
    }

    public Problem create(Problem.Definition definition, Map<Language, String> starter) {
        validate(definition);
        if (problems.existsBySlug(definition.slug())) {
            throw new ConflictException("SLUG_TAKEN", "A problem with slug '" + definition.slug() + "' already exists");
        }
        Problem problem = new Problem(definition.slug());
        problem.update(definition);
        problems.save(problem);
        saveStarter(problem.getId(), starter);
        return problem;
    }

    public Problem update(UUID id, Problem.Definition definition, Map<Language, String> starter) {
        validate(definition);
        Problem problem = get(id);
        if (!problem.getSlug().equals(definition.slug()) && problems.existsBySlug(definition.slug())) {
            throw new ConflictException("SLUG_TAKEN", "A problem with slug '" + definition.slug() + "' already exists");
        }
        problem.update(definition);
        saveStarter(id, starter);
        return problem;
    }

    public void archive(UUID id) {
        get(id).archive();
    }

    public TestCase addTestCase(UUID problemId, String input, String expectedOutput, boolean sample, Integer orderNo) {
        Problem problem = get(problemId);
        checkTestSize(problemId, input, expectedOutput, 0);
        int order = orderNo != null ? orderNo : testCases.maxOrderNo(problemId) + 1;
        problem.invalidateValidation();
        return testCases.save(new TestCase(problemId, input, expectedOutput, sample, order));
    }

    public TestCase updateTestCase(UUID problemId, UUID testCaseId, String input, String expectedOutput, boolean sample,
            Integer orderNo) {
        Problem problem = get(problemId);
        TestCase testCase = testCases.findByIdAndProblemId(testCaseId, problemId)
                .orElseThrow(() -> new NotFoundException("Test case", testCaseId));
        checkTestSize(problemId, input, expectedOutput,
                testCase.getInput().length() + testCase.getExpectedOutput().length());
        testCase.update(input, expectedOutput, sample, orderNo != null ? orderNo : testCase.getOrderNo());
        problem.invalidateValidation();
        return testCase;
    }

    public void deleteTestCase(UUID problemId, UUID testCaseId) {
        Problem problem = get(problemId);
        TestCase testCase = testCases.findByIdAndProblemId(testCaseId, problemId)
                .orElseThrow(() -> new NotFoundException("Test case", testCaseId));
        testCases.delete(testCase);
        problem.invalidateValidation();
    }

    public void markValidationPending(UUID problemId) {
        get(problemId).validationStarted();
    }

    public void recordValidation(UUID problemId, boolean passed, String message) {
        problems.findById(problemId).ifPresent(p -> p.validationFinished(passed, message, clock.instant()));
    }

    private void saveStarter(UUID problemId, Map<Language, String> starter) {
        if (starter == null) {
            return;
        }
        starter.forEach((language, code) -> {
            if (code == null || code.isBlank()) {
                return;
            }
            starterCodes.findByProblemIdAndLanguage(problemId, language)
                    .ifPresentOrElse(s -> s.changeCode(code),
                            () -> starterCodes.save(new StarterCode(problemId, language, code)));
        });
    }

    private void checkTestSize(UUID problemId, String input, String expected, long replacedBytes) {
        long size = (input == null ? 0 : input.length()) + (expected == null ? 0 : expected.length());
        if (size > MAX_TEST_BYTES) {
            throw new BadRequestException("TEST_TOO_LARGE", "A single test case may be at most 1 MB");
        }
        long existing = testCases.findByProblemIdOrderByOrderNo(problemId).stream()
                .mapToLong(t -> t.getInput().length() + t.getExpectedOutput().length())
                .sum();
        if (existing - replacedBytes + size > MAX_TOTAL_TEST_BYTES) {
            throw new BadRequestException("TESTS_TOO_LARGE", "All test cases of a problem may total at most 6 MB");
        }
    }

    private static void validate(Problem.Definition d) {
        if (d.hints() == null || d.hints().size() != 3) {
            throw new BadRequestException("INVALID_HINTS", "Exactly three hints are required (L1, L2, L3)");
        }
        if (d.tags() == null || d.tags().isEmpty()) {
            throw new BadRequestException("INVALID_TAGS", "At least one topic tag is required");
        }
    }
}
