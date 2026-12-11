package com.interviewprep.interview.session.web.dto;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.problem.service.ProblemModels.CandidateProblemView;
import com.interviewprep.interview.problem.service.ProblemModels.TopicCount;
import com.interviewprep.interview.session.domain.EndReason;
import com.interviewprep.interview.session.domain.EvaluationStatus;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Request/response shapes of the session API (docs/LLD.md section 7). */
public final class SessionDtos {

    public static final int MAX_HINTS = 3;

    private SessionDtos() {
    }

    public record StartSessionRequest(@NotNull Difficulty difficulty, @Size(max = 50) String topic,
            @NotNull Language language, @Size(max = 100) String targetCompany) {
    }

    public record PhaseChangeRequest(@NotNull Phase targetPhase) {
    }

    public record MessageRequest(@NotBlank @Size(max = 4000) String content) {
    }

    public record CodeRequest(@NotNull String code) {
    }

    public record SessionView(
            UUID id, Phase phase, Language language, Difficulty difficulty, String requestedTopic,
            String targetCompany, Instant startedAt, Instant endsAt, Instant endedAt, EndReason endReason,
            int durationLimitMin, int hintsUsed, int maxHints, int runCount, int submitCount,
            EvaluationStatus evaluationStatus, String finalVerdict, CandidateProblemView problem,
            List<MessageView> messages, String latestCode, Object latestSubmission) {
    }

    public record SessionSummary(UUID id, String problemTitle, Difficulty difficulty, List<String> tags,
            Language language, Phase phase, Instant startedAt, Instant endsAt, Instant endedAt,
            EvaluationStatus evaluationStatus, String finalVerdict) {
    }

    public record SessionOptions(List<Difficulty> difficulties, List<TopicCount> topics, List<LanguageOption> languages,
            int defaultDurationMin) {
    }

    public record LanguageOption(Language id, String label, boolean enabled) {
    }
}
