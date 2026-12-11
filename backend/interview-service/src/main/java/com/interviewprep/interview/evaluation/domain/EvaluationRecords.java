package com.interviewprep.interview.evaluation.domain;

/** Value types stored as JSON inside the evaluation row. */
public final class EvaluationRecords {

    private EvaluationRecords() {
    }

    public record ScoreEntry(RubricDimension dimension, String label, int score, String justification) {
    }

    /** Deterministic facts the report is based on. Correctness comes from the judge, never from the LLM. */
    public record Stats(int testsPassed, int testsTotal, boolean accepted, int hintsUsed, int maxHintLevel,
            long timeTakenMin, int runs, int submits, String expectedComplexity) {
    }
}
