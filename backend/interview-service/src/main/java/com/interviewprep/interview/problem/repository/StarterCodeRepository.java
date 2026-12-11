package com.interviewprep.interview.problem.repository;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.problem.domain.StarterCode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StarterCodeRepository extends JpaRepository<StarterCode, UUID> {

    Optional<StarterCode> findByProblemIdAndLanguage(UUID problemId, Language language);

    List<StarterCode> findByProblemId(UUID problemId);
}
