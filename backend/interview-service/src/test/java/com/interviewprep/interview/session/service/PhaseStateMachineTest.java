package com.interviewprep.interview.session.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.interview.session.domain.Phase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PhaseStateMachineTest {

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @CsvSource({
            "INTRO, APPROACH, true",
            "INTRO, CODING, true",
            "INTRO, REVIEW, false",
            "APPROACH, CODING, true",
            "APPROACH, INTRO, false",
            "APPROACH, REVIEW, false",
            "CODING, REVIEW, true",
            "CODING, APPROACH, false",
            "REVIEW, CODING, true",
            "REVIEW, INTRO, false",
            "COMPLETED, CODING, false",
            "ABANDONED, INTRO, false",
            "INTRO, COMPLETED, false",
    })
    void allowsOnlyTheDocumentedTransitions(Phase from, Phase to, boolean allowed) {
        assertThat(PhaseStateMachine.canTransition(from, to)).isEqualTo(allowed);
    }

    @ParameterizedTest
    @CsvSource({"INTRO, false, false", "APPROACH, true, false", "CODING, true, true", "REVIEW, true, true",
            "COMPLETED, false, false"})
    void runAndSubmitAvailabilityFollowsThePhase(Phase phase, boolean run, boolean submit) {
        assertThat(phase.allowsRun()).isEqualTo(run);
        assertThat(phase.allowsSubmit()).isEqualTo(submit);
    }
}
