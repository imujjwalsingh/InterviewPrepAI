package com.interviewprep.interview.interviewer.guard;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SolutionLeakGuardTest {

    private final SolutionLeakGuard guard = new SolutionLeakGuard();

    @Test
    void allowsNormalInterviewerTalk() {
        assertThat(guard.looksLikeCode("""
                Good question. What would a brute force look like, and what's its complexity?
                If the array is empty, what should you return?""")).isFalse();
        assertThat(guard.looksLikeCode("Think about which structure gives O(1) lookups, like a `HashMap`.")).isFalse();
    }

    @Test
    void allowsLevelThreeHintsAsPlainSteps() {
        assertThat(guard.looksLikeCode("""
                1. Sort the intervals by start time.
                2. Walk through them, keeping the end of the current merged block.
                3. When a start is after that end, close the block and start a new one.""")).isFalse();
    }

    @Test
    void flagsFencedCode() {
        assertThat(guard.looksLikeCode("Sure:\n```java\nint x = 1;\n```")).isTrue();
    }

    @Test
    void flagsUnfencedJava() {
        assertThat(guard.looksLikeCode("""
                Map<Integer, Integer> seen = new HashMap<>();
                for (int i = 0; i < n; i++) {
                    seen.put(a[i], i);
                }""")).isTrue();
    }

    @Test
    void flagsUnfencedPython() {
        assertThat(guard.looksLikeCode("""
                def solve(nums):
                    seen = {}
                    for i, x in enumerate(nums):
                        seen[x] = i""")).isTrue();
    }

    @Test
    void oneOrTwoCodeLikeLinesAreTolerated() {
        assertThat(guard.looksLikeCode("You could write `int mid = lo + (hi - lo) / 2;` to avoid overflow.")).isFalse();
    }
}
