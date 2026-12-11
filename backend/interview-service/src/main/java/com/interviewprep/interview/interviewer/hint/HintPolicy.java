package com.interviewprep.interview.interviewer.hint;

import com.interviewprep.interview.common.error.ConflictException;

/**
 * The 3-level hint ladder and what each level costs. L1 = a guiding question, L2 = the approach direction,
 * L3 = high-level steps (never code). Using a hint caps the approach/problem-solving score.
 */
public final class HintPolicy {

    public static final int MAX_LEVEL = 3;

    private HintPolicy() {
    }

    public static int nextLevel(int hintsUsed) {
        if (hintsUsed >= MAX_LEVEL) {
            throw new ConflictException("HINTS_EXHAUSTED", "You have used all " + MAX_LEVEL + " hints");
        }
        return hintsUsed + 1;
    }

    /** Highest approach score still reachable after hints up to {@code maxHintLevel}: 5, 4, 3, 2. */
    public static int approachScoreCap(int maxHintLevel) {
        return Math.max(2, 5 - Math.max(0, maxHintLevel));
    }
}
