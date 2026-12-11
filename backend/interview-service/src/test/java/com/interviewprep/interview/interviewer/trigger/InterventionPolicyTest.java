package com.interviewprep.interview.interviewer.trigger;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.submission.domain.SubmissionType;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class InterventionPolicyTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private final InterventionPolicy policy = new InterventionPolicy(new InterventionPolicy.Settings(
            Duration.ofMinutes(5), Duration.ofMinutes(4), 3, Duration.ofMinutes(3), 10));

    @Test
    void idleNudgeOnlyAfterFiveQuietMinutesOfCoding() {
        TriggerState state = TriggerState.initial().withProgress(T0, "h1", 10);
        assertThat(policy.idleNudgeDue(state, Phase.CODING, T0, T0.plusSeconds(4 * 60))).isFalse();
        assertThat(policy.idleNudgeDue(state, Phase.CODING, T0, T0.plusSeconds(5 * 60))).isTrue();
        assertThat(policy.idleNudgeDue(state, Phase.APPROACH, T0, T0.plusSeconds(10 * 60))).isFalse();
    }

    @Test
    void idleClockStartsWhenCodingStarts() {
        Instant codingStarted = T0.plusSeconds(20 * 60);
        assertThat(policy.idleNudgeDue(TriggerState.initial(), Phase.CODING, codingStarted,
                codingStarted.plusSeconds(60))).isFalse();
    }

    @Test
    void aNudgeResetsTheIdleClockSoSilenceIsNotSpammed() {
        TriggerState nudged = TriggerState.initial().withProgress(T0, "h1", 10).withIntervention(T0.plusSeconds(300));
        assertThat(policy.idleNudgeDue(nudged, Phase.CODING, T0, T0.plusSeconds(400))).isFalse();
        assertThat(policy.idleNudgeDue(nudged, Phase.CODING, T0, T0.plusSeconds(600))).isTrue();
    }

    @Test
    void whitespaceOnlyEditsAreNotProgress() {
        TriggerState state = TriggerState.initial().withProgress(T0, "same", 10);
        assertThat(policy.onSnapshot(state, "same", 12, T0.plusSeconds(60))).isEqualTo(state);
        assertThat(policy.onSnapshot(state, "changed", 12, T0.plusSeconds(60)).lastProgressAt())
                .isEqualTo(T0.plusSeconds(60));
    }

    @Test
    void threeIdenticalFailuresTriggerHelpOnce() {
        TriggerState s = TriggerState.initial();
        var first = policy.onSubmission(s, SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        var second = policy.onSubmission(first.state(), SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        var third = policy.onSubmission(second.state(), SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        assertThat(first.intervene()).isFalse();
        assertThat(second.intervene()).isFalse();
        assertThat(third.intervene()).isTrue();
        var fourth = policy.onSubmission(third.state(), SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        assertThat(fourth.intervene()).isFalse();
    }

    @Test
    void aDifferentFailureRestartsTheStreakAndAcceptedClearsIt() {
        var a = policy.onSubmission(TriggerState.initial(), SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        var b = policy.onSubmission(a.state(), SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        var c = policy.onSubmission(b.state(), SubmissionType.RUN, Verdict.COMPILATION_ERROR, T0);
        assertThat(c.state().failureStreak()).isEqualTo(1);
        var d = policy.onSubmission(c.state(), SubmissionType.RUN, Verdict.ACCEPTED, T0);
        assertThat(d.state().failureStreak()).isZero();
    }

    @Test
    void infrastructureErrorsAreNotTheCandidatesFailures() {
        var a = policy.onSubmission(TriggerState.initial(), SubmissionType.RUN, Verdict.WRONG_ANSWER, T0);
        var b = policy.onSubmission(a.state(), SubmissionType.RUN, Verdict.INTERNAL_ERROR, T0);
        assertThat(b.state().failureStreak()).isEqualTo(1);
    }

    @Test
    void failureHelpRespectsTheCooldown() {
        TriggerState recentlySpoke = TriggerState.initial().withIntervention(T0).withFailures(2, "WRONG_ANSWER");
        var outcome = policy.onSubmission(recentlySpoke, SubmissionType.RUN, Verdict.WRONG_ANSWER, T0.plusSeconds(60));
        assertThat(outcome.intervene()).isFalse();
    }

    @Test
    void directionCheckNeedsCodingAnApproachGrowthAndTime() {
        TriggerState grown = TriggerState.initial().withProgress(T0, "h", 25);
        assertThat(policy.directionCheckDue(grown, Phase.CODING, true, T0)).isTrue();
        assertThat(policy.directionCheckDue(grown, Phase.CODING, false, T0)).isFalse();
        assertThat(policy.directionCheckDue(grown, Phase.REVIEW, true, T0)).isFalse();

        TriggerState justChecked = grown.withDirectionCheck(T0, 20);
        assertThat(policy.directionCheckDue(justChecked.withProgress(T0, "h2", 40), Phase.CODING, true,
                T0.plusSeconds(60))).isFalse();
        assertThat(policy.directionCheckDue(justChecked.withProgress(T0, "h2", 40), Phase.CODING, true,
                T0.plusSeconds(200))).isTrue();
        assertThat(policy.directionCheckDue(justChecked.withProgress(T0, "h2", 25), Phase.CODING, true,
                T0.plusSeconds(200))).isFalse();
    }
}
