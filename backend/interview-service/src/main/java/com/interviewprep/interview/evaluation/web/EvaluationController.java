package com.interviewprep.interview.evaluation.web;

import com.interviewprep.interview.common.security.CurrentUserId;
import com.interviewprep.interview.evaluation.domain.Evaluation;
import com.interviewprep.interview.evaluation.domain.EvaluationRecords.ScoreEntry;
import com.interviewprep.interview.evaluation.domain.EvaluationRecords.Stats;
import com.interviewprep.interview.evaluation.domain.HireVerdict;
import com.interviewprep.interview.evaluation.service.EvaluationService;
import com.interviewprep.interview.evaluation.service.ReplayService;
import com.interviewprep.interview.evaluation.service.ReplayService.ReplayView;
import com.interviewprep.interview.evaluation.service.WeakTopicTracker;
import com.interviewprep.interview.evaluation.service.WeakTopicTracker.WeakTopicView;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Evaluation & progress")
@RestController
public class EvaluationController {

    private final EvaluationService evaluations;
    private final ReplayService replay;
    private final WeakTopicTracker weakTopics;

    public EvaluationController(EvaluationService evaluations, ReplayService replay, WeakTopicTracker weakTopics) {
        this.evaluations = evaluations;
        this.replay = replay;
        this.weakTopics = weakTopics;
    }

    @Operation(summary = "The report (status PENDING until generated; 404 for abandoned interviews)")
    @GetMapping("/api/coding-sessions/{id}/evaluation")
    public EvaluationView evaluation(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return evaluations.find(userId, id)
                .map(e -> EvaluationView.from(id, e))
                .orElseGet(() -> EvaluationView.pending(id));
    }

    @Operation(summary = "Timeline of messages, code snapshots, runs and hints")
    @GetMapping("/api/coding-sessions/{id}/replay")
    public ReplayView replay(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return replay.replay(userId, id);
    }

    @Operation(summary = "Topics to practise (spaced repetition): due first, then weakest")
    @GetMapping("/api/me/weak-topics")
    public List<WeakTopicView> weakTopics(@CurrentUserId UUID userId) {
        return weakTopics.weakTopics(userId);
    }

    public record EvaluationView(UUID sessionId, EvaluationStatus status, HireVerdict verdict, BigDecimal overallScore,
            List<ScoreEntry> scores, Stats stats, List<String> strengths, List<String> improvements,
            List<String> weakTopics, String summary, String generatedBy, Instant createdAt) {

        static EvaluationView from(UUID sessionId, Evaluation e) {
            return new EvaluationView(sessionId, e.getStatus(), e.getVerdict(), e.getOverallScore(),
                    e.getScores() == null ? List.of() : e.getScores(), e.getStats(),
                    nullToEmpty(e.getStrengths()), nullToEmpty(e.getImprovements()), nullToEmpty(e.getWeakTopics()),
                    e.getSummary(), e.getGeneratedBy(), e.getCompletedAt());
        }

        static EvaluationView pending(UUID sessionId) {
            return new EvaluationView(sessionId, EvaluationStatus.PENDING, null, null, List.of(), null, List.of(),
                    List.of(), List.of(), null, null, null);
        }

        private static List<String> nullToEmpty(List<String> list) {
            return list == null ? List.of() : list;
        }
    }
}
