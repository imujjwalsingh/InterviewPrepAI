package com.interviewprep.interview.submission.repository;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.submission.domain.Submission;
import com.interviewprep.interview.submission.domain.SubmissionStatus;
import com.interviewprep.interview.submission.domain.SubmissionType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Status transitions are compare-and-set, which is what makes Kafka redeliveries and races harmless. */
public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

    Optional<Submission> findByIdAndSessionId(UUID id, UUID sessionId);

    List<Submission> findTop20BySessionIdOrderByCreatedAtDesc(UUID sessionId);

    Optional<Submission> findFirstBySessionIdOrderByCreatedAtDesc(UUID sessionId);

    List<Submission> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);

    List<Submission> findBySessionIdAndTypeOrderByCreatedAtAsc(UUID sessionId, SubmissionType type);

    boolean existsBySessionIdAndStatusIn(UUID sessionId, Collection<SubmissionStatus> statuses);

    @Query("select s.id from Submission s where s.status in :statuses and s.createdAt < :before")
    List<UUID> findStuck(@Param("statuses") Collection<SubmissionStatus> statuses, @Param("before") Instant before);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Submission s set s.status = com.interviewprep.interview.submission.domain.SubmissionStatus.RUNNING,
                s.startedAt = :now
            where s.id = :id and s.status = com.interviewprep.interview.submission.domain.SubmissionStatus.QUEUED
            """)
    int markRunning(@Param("id") UUID id, @Param("now") Instant now);

    /** Applies a result unless one was already applied (duplicate delivery). A late result may still replace FAILED. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Submission s set s.status = :status, s.overallVerdict = :verdict, s.passedCount = :passed,
                s.compileOutput = :compileOutput, s.completedAt = :now
            where s.id = :id and s.status <> com.interviewprep.interview.submission.domain.SubmissionStatus.DONE
            """)
    int complete(@Param("id") UUID id, @Param("status") SubmissionStatus status, @Param("verdict") Verdict verdict,
            @Param("passed") int passed, @Param("compileOutput") String compileOutput, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Submission s set s.status = com.interviewprep.interview.submission.domain.SubmissionStatus.FAILED,
                s.overallVerdict = com.interviewprep.contract.Verdict.INTERNAL_ERROR, s.compileOutput = :reason,
                s.completedAt = :now
            where s.id = :id and s.status in (com.interviewprep.interview.submission.domain.SubmissionStatus.QUEUED,
                                              com.interviewprep.interview.submission.domain.SubmissionStatus.RUNNING)
            """)
    int markFailed(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Submission s set s.status = com.interviewprep.interview.submission.domain.SubmissionStatus.QUEUED,
                s.attempts = s.attempts + 1, s.overallVerdict = null, s.passedCount = null, s.compileOutput = null,
                s.startedAt = null, s.completedAt = null
            where s.id = :id and s.status = com.interviewprep.interview.submission.domain.SubmissionStatus.FAILED
            """)
    int requeue(@Param("id") UUID id);
}
