package com.interviewprep.interview.evaluation.domain;

/** Rubric dimensions and their weight in the overall score (weights sum to 1). */
public enum RubricDimension {
    PROBLEM_UNDERSTANDING("Problem understanding", 0.15),
    APPROACH("Approach & problem solving", 0.25),
    CORRECTNESS("Correctness", 0.25),
    CODE_QUALITY("Code quality", 0.15),
    COMPLEXITY_ANALYSIS("Complexity analysis", 0.10),
    COMMUNICATION("Communication", 0.10);

    private final String label;
    private final double weight;

    RubricDimension(String label, double weight) {
        this.label = label;
        this.weight = weight;
    }

    public String label() {
        return label;
    }

    public double weight() {
        return weight;
    }
}
