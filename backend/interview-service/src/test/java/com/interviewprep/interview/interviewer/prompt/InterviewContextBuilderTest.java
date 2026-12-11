package com.interviewprep.interview.interviewer.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InterviewContextBuilderTest {

    @Test
    void diffCountsAddedAndRemovedLinesIgnoringIndentation() {
        String before = "int a = 1;\nint b = 2;\nreturn a;";
        String after = "int a = 1;\n    int c = 3;\nreturn a + c;";
        assertThat(InterviewContextBuilder.diffSummary(before, after)).isEqualTo("+2/-2 lines");
    }

    @Test
    void identicalCodeHasNoChanges() {
        assertThat(InterviewContextBuilder.diffSummary("x\ny", "  x\ny  \n\n")).isEqualTo("no changes");
    }

    @Test
    void firstCodeIsReportedAsAllNew() {
        assertThat(InterviewContextBuilder.diffSummary(null, "a\n\nb")).startsWith("+2 lines");
    }

    @Test
    void longCodeIsTruncatedWithAMarker() {
        assertThat(InterviewContextBuilder.truncate("x".repeat(50), 10)).startsWith("xxxxxxxxxx\n[... 40 more");
        assertThat(InterviewContextBuilder.truncate("short", 10)).isEqualTo("short");
    }
}
