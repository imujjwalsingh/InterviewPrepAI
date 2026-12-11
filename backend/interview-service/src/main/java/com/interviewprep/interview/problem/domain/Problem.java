package com.interviewprep.interview.problem.domain;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.LastModifiedDate;

/**
 * A coding problem. The reference solution and approach are never sent to candidates: the approach is shown to the
 * AI interviewer "for its judgement only", and the solution is used to validate the tests in the sandbox.
 */
@Getter
@Entity
@Table(name = "problems")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Problem extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String slug;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String statement;

    @Column(name = "constraints_md", nullable = false, columnDefinition = "text")
    private String constraints;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Difficulty difficulty;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> tags;

    @Column(name = "time_limit_ms", nullable = false)
    private int timeLimitMs;

    @Column(name = "memory_limit_mb", nullable = false)
    private int memoryLimitMb;

    @Enumerated(EnumType.STRING)
    @Column(name = "comparator_type", nullable = false, length = 30)
    private ComparatorType comparatorType;

    @Column(name = "reference_solution", nullable = false, columnDefinition = "text")
    private String referenceSolution;

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_language", nullable = false, length = 20)
    private Language referenceLanguage;

    @Column(name = "reference_approach", nullable = false, columnDefinition = "text")
    private String referenceApproach;

    @Column(name = "expected_time_complexity", length = 50)
    private String expectedTimeComplexity;

    @Column(name = "expected_space_complexity", length = 50)
    private String expectedSpaceComplexity;

    /** Exactly three entries: L1 guiding question, L2 approach direction, L3 pseudo-steps (no code). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> hints;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "follow_ups", nullable = false, columnDefinition = "jsonb")
    private List<String> followUps;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProblemStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false, length = 20)
    private ValidationStatus validationStatus;

    @Column(name = "validation_message", columnDefinition = "text")
    private String validationMessage;

    @Column(name = "validated_at")
    private Instant validatedAt;

    @Version
    private long version;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Problem(String slug) {
        this.slug = slug;
        this.referenceLanguage = Language.JAVA;
        this.validationStatus = ValidationStatus.NOT_VALIDATED;
        this.status = ProblemStatus.DRAFT;
    }

    /** Replaces all editable fields. Any change to content invalidates a previous validation. */
    public void update(Definition d) {
        this.slug = d.slug();
        this.title = d.title();
        this.statement = d.statement();
        this.constraints = d.constraints() == null ? "" : d.constraints();
        this.difficulty = d.difficulty();
        this.tags = List.copyOf(d.tags());
        this.timeLimitMs = d.timeLimitMs();
        this.memoryLimitMb = d.memoryLimitMb();
        this.comparatorType = d.comparatorType();
        this.referenceSolution = d.referenceSolution();
        this.referenceApproach = d.referenceApproach();
        this.expectedTimeComplexity = d.expectedTimeComplexity();
        this.expectedSpaceComplexity = d.expectedSpaceComplexity();
        this.hints = List.copyOf(d.hints());
        this.followUps = List.copyOf(d.followUps());
        this.status = d.status();
        invalidateValidation();
    }

    public void archive() {
        this.status = ProblemStatus.ARCHIVED;
    }

    public void invalidateValidation() {
        this.validationStatus = ValidationStatus.NOT_VALIDATED;
        this.validationMessage = null;
        this.validatedAt = null;
    }

    public void validationStarted() {
        this.validationStatus = ValidationStatus.PENDING;
        this.validationMessage = null;
    }

    public void validationFinished(boolean passed, String message, Instant at) {
        this.validationStatus = passed ? ValidationStatus.PASSED : ValidationStatus.FAILED;
        this.validationMessage = message;
        this.validatedAt = at;
    }

    /** Editable content of a problem, shared by the admin API and the seeder. */
    public record Definition(
            String slug,
            String title,
            String statement,
            String constraints,
            Difficulty difficulty,
            List<String> tags,
            int timeLimitMs,
            int memoryLimitMb,
            ComparatorType comparatorType,
            String referenceSolution,
            String referenceApproach,
            String expectedTimeComplexity,
            String expectedSpaceComplexity,
            List<String> hints,
            List<String> followUps,
            ProblemStatus status) {
    }
}
