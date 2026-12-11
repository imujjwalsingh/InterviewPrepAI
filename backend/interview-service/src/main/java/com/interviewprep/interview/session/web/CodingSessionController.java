package com.interviewprep.interview.session.web;

import com.interviewprep.contract.Language;
import com.interviewprep.interview.common.ratelimit.RateLimited;
import com.interviewprep.interview.common.security.CurrentUserId;
import com.interviewprep.interview.problem.domain.Difficulty;
import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.session.service.SessionProperties;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.session.web.dto.SessionDtos.CodeRequest;
import com.interviewprep.interview.session.web.dto.SessionDtos.LanguageOption;
import com.interviewprep.interview.session.web.dto.SessionDtos.MessageRequest;
import com.interviewprep.interview.session.web.dto.SessionDtos.PhaseChangeRequest;
import com.interviewprep.interview.session.web.dto.SessionDtos.SessionOptions;
import com.interviewprep.interview.session.web.dto.SessionDtos.SessionSummary;
import com.interviewprep.interview.session.web.dto.SessionDtos.SessionView;
import com.interviewprep.interview.session.web.dto.SessionDtos.StartSessionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Coding sessions")
@RestController
@RequestMapping("/api/coding-sessions")
public class CodingSessionController {

    private final SessionService sessions;
    private final SessionViewAssembler assembler;
    private final ProblemCatalogService catalog;
    private final SessionProperties properties;

    public CodingSessionController(SessionService sessions, SessionViewAssembler assembler,
            ProblemCatalogService catalog, SessionProperties properties) {
        this.sessions = sessions;
        this.assembler = assembler;
        this.catalog = catalog;
        this.properties = properties;
    }

    @Operation(summary = "Choices for the setup screen")
    @GetMapping("/options")
    public SessionOptions options() {
        List<LanguageOption> languages = Arrays.stream(Language.values())
                .map(l -> new LanguageOption(l, l.label(), properties.languages().contains(l)))
                .toList();
        return new SessionOptions(List.of(Difficulty.values()), catalog.topics(), languages, properties.durationMin());
    }

    @Operation(summary = "Start an interview (closes any interview still in progress)")
    @RateLimited(policy = "session-start")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionView start(@CurrentUserId UUID userId, @Valid @RequestBody StartSessionRequest request) {
        return assembler.view(sessions.start(userId, request.difficulty(), request.topic(), request.language(),
                request.targetCompany()));
    }

    @Operation(summary = "My interviews, newest first")
    @GetMapping
    public List<SessionSummary> history(@CurrentUserId UUID userId) {
        return assembler.summaries(sessions.history(userId));
    }

    @Operation(summary = "The interview in progress, if any (204 when none)")
    @GetMapping("/active")
    public ResponseEntity<SessionSummary> active(@CurrentUserId UUID userId) {
        return sessions.active(userId)
                .map(s -> ResponseEntity.ok(assembler.summary(s)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Full session snapshot: problem (no hidden data), transcript, latest code and result")
    @GetMapping("/{id}")
    public SessionView get(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return assembler.view(sessions.ownedState(userId, id));
    }

    @Operation(summary = "Move to another phase (REST twin of the PHASE_ACK STOMP message)")
    @PostMapping("/{id}/phase")
    public SessionView changePhase(@CurrentUserId UUID userId, @PathVariable UUID id,
            @Valid @RequestBody PhaseChangeRequest request) {
        return assembler.view(sessions.changePhase(userId, id, request.targetPhase()));
    }

    @Operation(summary = "Say something to the interviewer (REST twin of USER_MESSAGE)")
    @RateLimited(policy = "chat")
    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void message(@CurrentUserId UUID userId, @PathVariable UUID id, @Valid @RequestBody MessageRequest request) {
        sessions.postUserMessage(userId, id, request.content());
    }

    @Operation(summary = "Editor snapshot after an idle pause (REST twin of CODE_SNAPSHOT)")
    @RateLimited(policy = "snapshot")
    @PostMapping("/{id}/snapshots")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void snapshot(@CurrentUserId UUID userId, @PathVariable UUID id, @Valid @RequestBody CodeRequest request) {
        sessions.recordIdleSnapshot(userId, id, request.code());
    }

    @Operation(summary = "End the interview; the evaluation is generated asynchronously")
    @PostMapping("/{id}/end")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SessionView end(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return assembler.view(sessions.end(userId, id));
    }
}
