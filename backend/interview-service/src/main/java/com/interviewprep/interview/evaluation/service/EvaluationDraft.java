package com.interviewprep.interview.evaluation.service;

import java.util.List;

/**
 * What the LLM (or the offline heuristic) contributes to an evaluation: judgement on the dimensions that need it, with
 * one-line evidence each. Correctness is deliberately absent: it comes from the judge.
 */
public record EvaluationDraft(
        ScoreItem problemUnderstanding,
        ScoreItem approach,
        ScoreItem codeQuality,
        ScoreItem complexityAnalysis,
        ScoreItem communication,
        List<String> strengths,
        List<String> improvements,
        String summary) {

    public record ScoreItem(int score, String justification) {
    }
}
