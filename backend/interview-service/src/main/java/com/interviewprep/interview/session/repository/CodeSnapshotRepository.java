package com.interviewprep.interview.session.repository;

import com.interviewprep.interview.session.domain.CodeSnapshot;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CodeSnapshotRepository extends JpaRepository<CodeSnapshot, UUID> {

    List<CodeSnapshot> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);

    Optional<CodeSnapshot> findFirstBySessionIdOrderByCreatedAtDesc(UUID sessionId);

    Optional<CodeSnapshot> findFirstBySessionIdAndCreatedAtLessThanEqualOrderByCreatedAtDesc(UUID sessionId,
            java.time.Instant at);
}
