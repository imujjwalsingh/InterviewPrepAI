package com.interviewprep.interview.submission.repository;

import com.interviewprep.interview.submission.domain.SubmissionResult;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubmissionResultRepository extends JpaRepository<SubmissionResult, UUID> {

    List<SubmissionResult> findBySubmissionIdOrderByOrderNoAsc(UUID submissionId);

    List<SubmissionResult> findBySubmissionIdInOrderByOrderNoAsc(Collection<UUID> submissionIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from SubmissionResult r where r.submissionId = :submissionId")
    int deleteBySubmissionId(@Param("submissionId") UUID submissionId);
}
