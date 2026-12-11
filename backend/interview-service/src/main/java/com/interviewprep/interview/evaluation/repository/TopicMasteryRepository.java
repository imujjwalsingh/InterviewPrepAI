package com.interviewprep.interview.evaluation.repository;

import com.interviewprep.interview.evaluation.domain.TopicMastery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicMasteryRepository extends JpaRepository<TopicMastery, UUID> {

    Optional<TopicMastery> findByUserIdAndTopic(UUID userId, String topic);

    List<TopicMastery> findByUserIdOrderByNextReviewAtAsc(UUID userId);
}
