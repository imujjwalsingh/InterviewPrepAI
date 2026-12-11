package com.interviewprep.contract;

/** How a test's actual output is compared with the expected output (after newline/trailing-space normalisation). */
public enum ComparatorType {
    /** Line-by-line equality. */
    EXACT,
    /** Whitespace-insensitive token equality. */
    TOKENS,
    /** Same multiset of lines, any order. */
    UNORDERED_LINES,
    /** Token-wise; numeric tokens equal within absolute/relative 1e-6. */
    FLOAT_1E6
}
