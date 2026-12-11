package com.interviewprep.interview.evaluation.service;

import com.interviewprep.interview.evaluation.domain.EvaluationRecords.ScoreEntry;
import com.interviewprep.interview.evaluation.domain.HireVerdict;
import com.interviewprep.interview.evaluation.domain.RubricDimension;
import com.interviewprep.interview.evaluation.service.EvaluationDraft.ScoreItem;
import com.interviewprep.interview.interviewer.hint.HintPolicy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns facts + a draft into the final, reproducible result: "the LLM interprets, the rules decide".
 * <ul>
 *   <li>Correctness comes from the judge's pass rate, never from the LLM.</li>
 *   <li>The approach score is capped by the deepest hint used (5/4/3/2).</li>
 *   <li>Overall = weighted average; the verdict needs both a high overall and high correctness.</li>
 * </ul>
 */
public final class ScoringPolicy {

    private ScoringPolicy() {
    }

    public static Result score(EvaluationDraft draft, EvaluationFacts facts) {
        List<ScoreEntry> scores = new ArrayList<>();
        scores.add(entry(RubricDimension.PROBLEM_UNDERSTANDING, draft.problemUnderstanding(), 5));
        int approachCap = HintPolicy.approachScoreCap(facts.maxHintLevel());
        scores.add(entry(RubricDimension.APPROACH, draft.approach(), approachCap));
        int correctness = correctnessScore(facts);
        scores.add(new ScoreEntry(RubricDimension.CORRECTNESS, RubricDimension.CORRECTNESS.label(), correctness,
                correctnessJustification(facts)));
        scores.add(entry(RubricDimension.CODE_QUALITY, draft.codeQuality(), 5));
        scores.add(entry(RubricDimension.COMPLEXITY_ANALYSIS, draft.complexityAnalysis(), 5));
        scores.add(entry(RubricDimension.COMMUNICATION, draft.communication(), 5));

        double overall = scores.stream().mapToDouble(s -> s.score() * s.dimension().weight()).sum();
        BigDecimal rounded = BigDecimal.valueOf(overall).setScale(2, RoundingMode.HALF_UP);
        HireVerdict verdict = verdict(overall, correctness);
        int approach = scores.get(1).score();
        boolean struggled = correctness <= 3 || facts.maxHintLevel() >= 2 || approach <= 2;
        List<String> weakTopics = struggled ? facts.topics() : List.of();
        return new Result(scores, rounded, verdict, weakTopics, struggled);
    }

    /** 100% → 5, ≥80% → 4, ≥50% → 3, >0 → 2, else 1. Without any Submit, passing samples on Run earns a 2. */
    public static int correctnessScore(EvaluationFacts f) {
        if (!f.submitted()) {
            return f.samplesPassedOnRun() ? 2 : 1;
        }
        if (f.accepted() || f.passRate() >= 1.0) {
            return 5;
        }
        if (f.passRate() >= 0.8) {
            return 4;
        }
        if (f.passRate() >= 0.5) {
            return 3;
        }
        return f.testsPassed() > 0 ? 2 : 1;
    }

    static HireVerdict verdict(double overall, int correctness) {
        if (overall >= 4.2 && correctness == 5) {
            return HireVerdict.STRONG_HIRE;
        }
        if (overall >= 3.4 && correctness >= 4) {
            return HireVerdict.HIRE;
        }
        if (overall >= 2.6) {
            return HireVerdict.LEAN_NO;
        }
        return HireVerdict.NO_HIRE;
    }

    private static ScoreEntry entry(RubricDimension dimension, ScoreItem item, int cap) {
        int raw = item == null ? 3 : item.score();
        int score = Math.max(1, Math.min(cap, raw));
        String justification = item == null || item.justification() == null || item.justification().isBlank()
                ? "No specific evidence recorded." : item.justification().strip();
        if (score < raw && dimension == RubricDimension.APPROACH) {
            justification += " (capped at " + cap + " because hints were used)";
        }
        return new ScoreEntry(dimension, dimension.label(), score, justification);
    }

    private static String correctnessJustification(EvaluationFacts f) {
        if (!f.submitted()) {
            return f.samplesPassedOnRun()
                    ? "Never submitted; the sample tests passed on Run."
                    : "No submission, and no Run passed the sample tests.";
        }
        String base = "Best submission passed " + f.testsPassed() + "/" + f.testsTotal() + " tests";
        return f.accepted() ? base + ", accepted." : base + "; no submission was fully accepted.";
    }

    public record Result(List<ScoreEntry> scores, BigDecimal overall, HireVerdict verdict, List<String> weakTopics,
            boolean struggled) {
    }
}
