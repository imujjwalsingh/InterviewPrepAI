package com.interviewprep.interview.evaluation.service;

import com.interviewprep.interview.evaluation.domain.TopicMastery;
import com.interviewprep.interview.evaluation.repository.TopicMasteryRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Feeds each finished interview into the per-topic spaced-repetition schedule and serves "what should I practise?". */
@Service
public class WeakTopicTracker {

    private final TopicMasteryRepository repository;
    private final Clock clock;

    public WeakTopicTracker(TopicMasteryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void record(UUID userId, List<String> topics, boolean struggled, double overallScore) {
        Instant now = clock.instant();
        for (String topic : topics) {
            TopicMastery mastery = repository.findByUserIdAndTopic(userId, topic)
                    .orElseGet(() -> repository.save(new TopicMastery(userId, topic)));
            mastery.recordAttempt(struggled, overallScore * 20, now);
        }
    }

    /** Due topics first, then the weakest. */
    @Transactional(readOnly = true)
    public List<WeakTopicView> weakTopics(UUID userId) {
        Instant now = clock.instant();
        return repository.findByUserIdOrderByNextReviewAtAsc(userId).stream()
                .map(m -> new WeakTopicView(m.getTopic(), m.getAttempts(), m.getStruggles(),
                        m.getMasteryScore().doubleValue(), m.getLastPracticedAt(), m.getNextReviewAt(),
                        m.getNextReviewAt() != null && !m.getNextReviewAt().isAfter(now)))
                .sorted(Comparator.comparing(WeakTopicView::due).reversed()
                        .thenComparingDouble(WeakTopicView::masteryScore))
                .toList();
    }

    public record WeakTopicView(String topic, int attempts, int struggles, double masteryScore,
            Instant lastPracticedAt, Instant nextReviewAt, boolean due) {
    }
}
