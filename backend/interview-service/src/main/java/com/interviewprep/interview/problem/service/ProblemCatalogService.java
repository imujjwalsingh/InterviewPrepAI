package com.interviewprep.interview.problem.service;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.error.NotFoundException;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.problem.domain.Problem;
import com.interviewprep.interview.problem.domain.TestCase;
import com.interviewprep.interview.problem.repository.ProblemRepository;
import com.interviewprep.interview.problem.repository.StarterCodeRepository;
import com.interviewprep.interview.problem.repository.TestCaseRepository;
import com.interviewprep.interview.problem.service.ProblemModels.CandidateProblemView;
import com.interviewprep.interview.problem.service.ProblemModels.ExecutionSpec;
import com.interviewprep.interview.problem.service.ProblemModels.InterviewerBrief;
import com.interviewprep.interview.problem.service.ProblemModels.ProblemLabel;
import com.interviewprep.interview.problem.service.ProblemModels.SampleTest;
import com.interviewprep.interview.problem.service.ProblemModels.TestData;
import com.interviewprep.interview.problem.service.ProblemModels.TopicCount;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side of the problem bank, used by the session, submission, interviewer and evaluation modules. */
@Service
@Transactional(readOnly = true)
public class ProblemCatalogService {

    private final ProblemRepository problems;
    private final TestCaseRepository testCases;
    private final StarterCodeRepository starterCodes;

    public ProblemCatalogService(ProblemRepository problems, TestCaseRepository testCases,
            StarterCodeRepository starterCodes) {
        this.problems = problems;
        this.testCases = testCases;
        this.starterCodes = starterCodes;
    }

    /**
     * Picks a published problem for a new session: random among matches, preferring ones the user hasn't attempted.
     */
    public Optional<UUID> pick(Difficulty difficulty, String topic, Set<UUID> attempted) {
        List<UUID> candidates = topic == null || topic.isBlank()
                ? problems.findPublishedIds(difficulty.name())
                : problems.findPublishedIdsByTopic(difficulty.name(), topic);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        List<UUID> fresh = candidates.stream().filter(id -> !attempted.contains(id)).toList();
        List<UUID> pool = fresh.isEmpty() ? candidates : fresh;
        return Optional.of(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
    }

    public CandidateProblemView candidateView(UUID problemId, Language language) {
        Problem p = load(problemId);
        List<SampleTest> samples = testCases.findByProblemIdAndSampleTrueOrderByOrderNo(problemId).stream()
                .map(t -> new SampleTest(t.getId(), t.getOrderNo(), t.getInput(), t.getExpectedOutput()))
                .toList();
        String starter = starterCodes.findByProblemIdAndLanguage(problemId, language)
                .map(s -> s.getCode())
                .orElseGet(() -> StarterTemplates.defaultFor(language));
        return new CandidateProblemView(p.getId(), p.getSlug(), p.getTitle(), p.getStatement(), p.getConstraints(),
                p.getDifficulty(), p.getTags(), p.getTimeLimitMs(), p.getMemoryLimitMb(), samples, starter);
    }

    public InterviewerBrief brief(UUID problemId) {
        Problem p = load(problemId);
        return new InterviewerBrief(p.getId(), p.getTitle(), p.getStatement(), p.getConstraints(), p.getDifficulty(),
                p.getTags(), p.getReferenceApproach(), p.getExpectedTimeComplexity(), p.getExpectedSpaceComplexity(),
                p.getHints(), p.getFollowUps());
    }

    /** @param includeHidden false for Run (samples only), true for Submit and validation */
    public ExecutionSpec executionSpec(UUID problemId, boolean includeHidden) {
        Problem p = load(problemId);
        List<TestCase> tests = includeHidden
                ? testCases.findByProblemIdOrderByOrderNo(problemId)
                : testCases.findByProblemIdAndSampleTrueOrderByOrderNo(problemId);
        List<TestData> data = tests.stream()
                .map(t -> new TestData(t.getId(), t.getOrderNo(), t.getInput(), t.getExpectedOutput(), t.isSample()))
                .toList();
        return new ExecutionSpec(p.getId(), p.getTimeLimitMs(), p.getMemoryLimitMb(), p.getComparatorType(), data,
                p.getReferenceSolution(), p.getReferenceLanguage());
    }

    /** Sample tests keyed by id, to show input/expected next to a result. */
    public Map<UUID, SampleTest> samplesById(UUID problemId) {
        return testCases.findByProblemIdAndSampleTrueOrderByOrderNo(problemId).stream()
                .collect(Collectors.toMap(TestCase::getId,
                        t -> new SampleTest(t.getId(), t.getOrderNo(), t.getInput(), t.getExpectedOutput())));
    }

    public ProblemLabel label(UUID problemId) {
        Problem p = load(problemId);
        return new ProblemLabel(p.getId(), p.getTitle(), p.getDifficulty(), p.getTags());
    }

    public Map<UUID, ProblemLabel> labels(Collection<UUID> problemIds) {
        return problems.findAllById(problemIds).stream()
                .map(p -> new ProblemLabel(p.getId(), p.getTitle(), p.getDifficulty(), p.getTags()))
                .collect(Collectors.toMap(ProblemLabel::id, Function.identity()));
    }

    public List<TopicCount> topics() {
        return problems.countPublishedByTopic().stream()
                .map(t -> new TopicCount(t.getTopic(), t.getCount()))
                .toList();
    }

    private Problem load(UUID problemId) {
        return problems.findById(problemId).orElseThrow(() -> new NotFoundException("Problem", problemId));
    }
}
