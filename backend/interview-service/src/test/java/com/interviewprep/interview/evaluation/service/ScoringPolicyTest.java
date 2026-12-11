package com.interviewprep.interview.evaluation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.interview.evaluation.domain.HireVerdict;
import com.interviewprep.interview.evaluation.domain.RubricDimension;
import com.interviewprep.interview.evaluation.service.EvaluationDraft.ScoreItem;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ScoringPolicyTest {

    @ParameterizedTest(name = "{0}/{1} accepted={2} → {3}")
    @CsvSource({
            "12, 12, true, 5",
            "10, 12, false, 4",
            "6, 12, false, 3",
            "1, 12, false, 2",
            "0, 12, false, 1",
    })
    void correctnessComesFromThePassRate(int passed, int total, boolean accepted, int expected) {
        assertThat(ScoringPolicy.correctnessScore(facts(passed, total, true, accepted, false, 0))).isEqualTo(expected);
    }

    @Test
    void noSubmitButPassingSamplesIsTwo() {
        assertThat(ScoringPolicy.correctnessScore(facts(0, 0, false, false, true, 0))).isEqualTo(2);
        assertThat(ScoringPolicy.correctnessScore(facts(0, 0, false, false, false, 0))).isEqualTo(1);
    }

    @Test
    void hintsCapTheApproachScoreButNotOthers() {
        ScoringPolicy.Result result = ScoringPolicy.score(draft(5), facts(12, 12, true, true, true, 2));
        assertThat(score(result, RubricDimension.APPROACH)).isEqualTo(3);
        assertThat(score(result, RubricDimension.CODE_QUALITY)).isEqualTo(5);
        assertThat(result.scores().stream().filter(s -> s.dimension() == RubricDimension.APPROACH)
                .findFirst().orElseThrow().justification()).contains("capped");
    }

    @Test
    void theLlmCannotInflateCorrectness() {
        ScoringPolicy.Result result = ScoringPolicy.score(draft(5), facts(3, 12, true, false, true, 0));
        assertThat(score(result, RubricDimension.CORRECTNESS)).isEqualTo(2);
        assertThat(result.verdict()).isNotIn(HireVerdict.STRONG_HIRE, HireVerdict.HIRE);
    }

    @Test
    void strongHireNeedsHighOverallAndFullCorrectness() {
        ScoringPolicy.Result result = ScoringPolicy.score(draft(5), facts(12, 12, true, true, true, 0));
        assertThat(result.overall().doubleValue()).isEqualTo(5.0);
        assertThat(result.verdict()).isEqualTo(HireVerdict.STRONG_HIRE);
        assertThat(result.weakTopics()).isEmpty();
    }

    @Test
    void strugglingMarksTheProblemTopicsAsWeak() {
        ScoringPolicy.Result result = ScoringPolicy.score(draft(3), facts(5, 12, true, false, true, 3));
        assertThat(result.struggled()).isTrue();
        assertThat(result.weakTopics()).containsExactly("graphs", "trees");
    }

    @Test
    void scoresAreClampedToOneToFive() {
        ScoringPolicy.Result result = ScoringPolicy.score(draft(9), facts(12, 12, true, true, true, 0));
        assertThat(result.scores()).allSatisfy(s -> assertThat(s.score()).isBetween(1, 5));
    }

    private static int score(ScoringPolicy.Result result, RubricDimension dimension) {
        return result.scores().stream().filter(s -> s.dimension() == dimension).findFirst().orElseThrow().score();
    }

    private static EvaluationDraft draft(int score) {
        ScoreItem item = new ScoreItem(score, "evidence");
        return new EvaluationDraft(item, item, item, item, item, List.of("s"), List.of("i"), "summary");
    }

    private static EvaluationFacts facts(int passed, int total, boolean submitted, boolean accepted,
            boolean samplesPassed, int maxHintLevel) {
        return new EvaluationFacts(passed, total, submitted, accepted, samplesPassed, maxHintLevel, maxHintLevel, 30,
                4, 2, "O(n)", List.of("graphs", "trees"));
    }
}
