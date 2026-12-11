package com.interviewprep.interview.problem.domain;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Starter code per language. {@code driverCode} is reserved for the phase-2 function-signature harness (a hidden
 * driver that parses input and calls the candidate's method); unused in the stdin/stdout MVP.
 */
@Getter
@Entity
@Table(name = "starter_code")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StarterCode extends BaseEntity {

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Language language;

    @Column(nullable = false, columnDefinition = "text")
    private String code;

    @Column(name = "driver_code", columnDefinition = "text")
    private String driverCode;

    public StarterCode(UUID problemId, Language language, String code) {
        this.problemId = problemId;
        this.language = language;
        this.code = code;
    }

    public void changeCode(String code) {
        this.code = code;
    }
}
