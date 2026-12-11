package com.interviewprep.interview.problem.domain;

import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** stdin → expected stdout. Sample tests are visible to the candidate; hidden ones never leave the backend. */
@Getter
@Entity
@Table(name = "test_cases")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestCase extends BaseEntity {

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Column(nullable = false, columnDefinition = "text")
    private String input;

    @Column(name = "expected_output", nullable = false, columnDefinition = "text")
    private String expectedOutput;

    @Column(name = "is_sample", nullable = false)
    private boolean sample;

    @Column(name = "order_no", nullable = false)
    private int orderNo;

    public TestCase(UUID problemId, String input, String expectedOutput, boolean sample, int orderNo) {
        this.problemId = problemId;
        update(input, expectedOutput, sample, orderNo);
    }

    public void update(String input, String expectedOutput, boolean sample, int orderNo) {
        this.input = normalize(input);
        this.expectedOutput = normalize(expectedOutput);
        this.sample = sample;
        this.orderNo = orderNo;
    }

    /** Test data is stored with LF line endings regardless of how it was authored. */
    static String normalize(String text) {
        return text == null ? "" : text.replace("\r\n", "\n");
    }
}
