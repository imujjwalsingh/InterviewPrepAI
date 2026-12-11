package com.interviewprep.worker.judge;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.contract.ComparatorType;
import org.junit.jupiter.api.Test;

class OutputComparatorTest {

    @Test
    void exactIgnoresLineEndingsAndTrailingWhitespace() {
        assertThat(OutputComparator.matches(ComparatorType.EXACT, "1 2\n3\n", "1 2  \r\n3\r\n\r\n")).isTrue();
        assertThat(OutputComparator.matches(ComparatorType.EXACT, "10", "10\n")).isTrue();
    }

    @Test
    void exactIsSensitiveToInnerWhitespaceAndOrder() {
        assertThat(OutputComparator.matches(ComparatorType.EXACT, "1 2", "1  2")).isFalse();
        assertThat(OutputComparator.matches(ComparatorType.EXACT, "1\n2", "2\n1")).isFalse();
        assertThat(OutputComparator.matches(ComparatorType.EXACT, "1", "")).isFalse();
    }

    @Test
    void tokensIgnoreAllWhitespaceLayout() {
        assertThat(OutputComparator.matches(ComparatorType.TOKENS, "1 2 3", "1\n2   3\n")).isTrue();
        assertThat(OutputComparator.matches(ComparatorType.TOKENS, "1 2 3", "1 2")).isFalse();
    }

    @Test
    void unorderedLinesCompareAsMultiset() {
        assertThat(OutputComparator.matches(ComparatorType.UNORDERED_LINES, "a\nb\nb", "b\na\nb")).isTrue();
        assertThat(OutputComparator.matches(ComparatorType.UNORDERED_LINES, "a\nb\nb", "a\na\nb")).isFalse();
    }

    @Test
    void floatsWithinToleranceMatch() {
        assertThat(OutputComparator.matches(ComparatorType.FLOAT_1E6, "0.3333333", "0.33333331")).isTrue();
        assertThat(OutputComparator.matches(ComparatorType.FLOAT_1E6, "1000000.0", "1000000.5")).isTrue();
        assertThat(OutputComparator.matches(ComparatorType.FLOAT_1E6, "0.5", "0.51")).isFalse();
        assertThat(OutputComparator.matches(ComparatorType.FLOAT_1E6, "0.5", "NaN")).isFalse();
        assertThat(OutputComparator.matches(ComparatorType.FLOAT_1E6, "yes 0.5", "no 0.5")).isFalse();
    }
}
