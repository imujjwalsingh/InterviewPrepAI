package com.interviewprep.interview.evaluation.service;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.evaluation.domain.EvaluationRecords.Stats;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.submission.domain.SubmissionStatus;
import com.interviewprep.interview.submission.domain.SubmissionType;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionRecord;
import java.time.Instant;
import java.util.List;

/**
 * Deterministic facts about a session, computed from the judge's results and the session counters. These, not the
 * LLM's impressions, decide correctness and cap the other scores.
 *
 * @param testsPassed / testsTotal from the best Submit (most tests passed)
 */
public record EvaluationFacts(int testsPassed, int testsTotal, boolean submitted, boolean accepted,
        boolean samplesPassedOnRun, int hintsUsed, int maxHintLevel, long timeTakenMin, int runs, int submits,
        String expectedComplexity, List<String> topics) {

    public static EvaluationFacts of(SessionState session, List<SubmissionRecord> submissions, String expectedComplexity,
            List<String> topics, Instant now) {
        List<SubmissionRecord> submits = submissions.stream()
                .filter(s -> s.type() == SubmissionType.SUBMIT && s.status() == SubmissionStatus.DONE)
                .toList();
        SubmissionRecord best = submits.stream()
                .max((a, b) -> Integer.compare(nz(a.passedCount()), nz(b.passedCount())))
                .orElse(null);
        boolean accepted = submits.stream().anyMatch(s -> s.overallVerdict() == Verdict.ACCEPTED);
        boolean samplesPassed = submissions.stream()
                .anyMatch(s -> s.type() == SubmissionType.RUN && s.overallVerdict() == Verdict.ACCEPTED);
        return new EvaluationFacts(best == null ? 0 : nz(best.passedCount()), best == null ? 0 : nz(best.totalCount()),
                !submits.isEmpty(), accepted, samplesPassed, session.hintsUsed(), session.maxHintLevel(),
                session.minutesElapsed(now), session.runCount(), session.submitCount(), expectedComplexity, topics);
    }

    public double passRate() {
        return testsTotal == 0 ? 0 : (double) testsPassed / testsTotal;
    }

    public Stats toStats() {
        return new Stats(testsPassed, testsTotal, accepted, hintsUsed, maxHintLevel, timeTakenMin, runs, submits,
                expectedComplexity);
    }

    private static int nz(Integer i) {
        return i == null ? 0 : i;
    }
}
