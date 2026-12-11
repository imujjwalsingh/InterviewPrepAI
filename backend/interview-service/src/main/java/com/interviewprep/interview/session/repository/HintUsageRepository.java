package com.interviewprep.interview.session.repository;

import com.interviewprep.interview.session.domain.HintUsage;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HintUsageRepository extends JpaRepository<HintUsage, UUID> {

    List<HintUsage> findBySessionIdOrderByLevelAsc(UUID sessionId);
}
