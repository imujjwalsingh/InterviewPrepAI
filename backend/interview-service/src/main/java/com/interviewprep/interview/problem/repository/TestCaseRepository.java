package com.interviewprep.interview.problem.repository;

import com.interviewprep.interview.problem.domain.TestCase;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TestCaseRepository extends JpaRepository<TestCase, UUID> {

    List<TestCase> findByProblemIdOrderByOrderNo(UUID problemId);

    List<TestCase> findByProblemIdAndSampleTrueOrderByOrderNo(UUID problemId);

    Optional<TestCase> findByIdAndProblemId(UUID id, UUID problemId);

    long countByProblemId(UUID problemId);

    long countByProblemIdAndSampleTrue(UUID problemId);

    @Query("select coalesce(max(t.orderNo), 0) from TestCase t where t.problemId = :problemId")
    int maxOrderNo(UUID problemId);
}
