package com.interviewprep.interview.evaluation.repository;

import com.interviewprep.interview.evaluation.domain.Evaluation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<Evaluation, UUID> {

    Optional<Evaluation> findBySessionId(UUID sessionId);
}
