package com.interviewprep.interview.interviewer.hint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interviewprep.interview.common.error.ConflictException;
import org.junit.jupiter.api.Test;

class HintPolicyTest {

    @Test
    void hintsAreSequential() {
        assertThat(HintPolicy.nextLevel(0)).isEqualTo(1);
        assertThat(HintPolicy.nextLevel(2)).isEqualTo(3);
        assertThatThrownBy(() -> HintPolicy.nextLevel(3)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("all 3 hints");
    }

    @Test
    void deeperHintsCostMore() {
        assertThat(HintPolicy.approachScoreCap(0)).isEqualTo(5);
        assertThat(HintPolicy.approachScoreCap(1)).isEqualTo(4);
        assertThat(HintPolicy.approachScoreCap(2)).isEqualTo(3);
        assertThat(HintPolicy.approachScoreCap(3)).isEqualTo(2);
    }
}
