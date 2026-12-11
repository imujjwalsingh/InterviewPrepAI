package com.interviewprep.interview.session.repository;

import com.interviewprep.interview.session.domain.CodingSession;
import com.interviewprep.interview.session.domain.EndReason;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import com.interviewprep.interview.session.domain.Phase;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Updates that race are compare-and-set statements: the WHERE clause states the expected current value, and the
 * returned row count says whether this caller won. No locks, no lost updates.
 */
public interface CodingSessionRepository extends JpaRepository<CodingSession, UUID> {

    Optional<CodingSession> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByIdAndUserId(UUID id, UUID userId);

    Optional<CodingSession> findFirstByUserIdAndPhaseIn(UUID userId, Collection<Phase> phases);

    List<CodingSession> findTop50ByUserIdOrderByCreatedAtDesc(UUID userId);

    List<CodingSession> findByPhaseIn(Collection<Phase> phases);

    List<CodingSession> findByEvaluationStatus(EvaluationStatus status);

    @Query("select distinct s.problemId from CodingSession s where s.userId = :userId")
    Set<UUID> findAttemptedProblemIds(@Param("userId") UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CodingSession s set s.phase = :to, s.phaseChangedAt = :now
            where s.id = :id and s.phase = :from
            """)
    int transition(@Param("id") UUID id, @Param("from") Phase from, @Param("to") Phase to, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CodingSession s
            set s.phase = :to, s.phaseChangedAt = :now, s.endedAt = :now, s.endReason = :reason,
                s.evaluationStatus = :evaluationStatus
            where s.id = :id and s.phase in :active
            """)
    int end(@Param("id") UUID id, @Param("to") Phase to, @Param("reason") EndReason reason,
            @Param("evaluationStatus") EvaluationStatus evaluationStatus, @Param("now") Instant now,
            @Param("active") Collection<Phase> active);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.warned15 = true where s.id = :id and s.warned15 = false")
    int markWarned15(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.warned5 = true where s.id = :id and s.warned5 = false")
    int markWarned5(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.runCount = s.runCount + 1 where s.id = :id")
    int incrementRuns(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.submitCount = s.submitCount + 1 where s.id = :id")
    int incrementSubmits(@Param("id") UUID id);

    /** Hints are sequential: level N is granted only if exactly N-1 were used. Two concurrent clicks give one hint. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CodingSession s set s.hintsUsed = :level, s.maxHintLevel = :level
            where s.id = :id and s.hintsUsed = :level - 1
            """)
    int recordHint(@Param("id") UUID id, @Param("level") int level);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.latestCode = :code where s.id = :id")
    int updateLatestCode(@Param("id") UUID id, @Param("code") String code);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.approachSummary = :summary where s.id = :id")
    int updateApproachSummary(@Param("id") UUID id, @Param("summary") String summary);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CodingSession s set s.conversationSummary = :summary, s.summarizedMessageCount = :count
            where s.id = :id
            """)
    int updateConversationSummary(@Param("id") UUID id, @Param("summary") String summary, @Param("count") int count);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CodingSession s set s.evaluationStatus = :status, s.finalVerdict = :verdict where s.id = :id")
    int updateEvaluation(@Param("id") UUID id, @Param("status") EvaluationStatus status,
            @Param("verdict") String verdict);
}
