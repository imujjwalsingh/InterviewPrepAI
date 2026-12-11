package com.interviewprep.interview.submission.web;

import com.interviewprep.interview.common.ratelimit.RateLimited;
import com.interviewprep.interview.common.security.CurrentUserId;
import com.interviewprep.interview.submission.domain.SubmissionType;
import com.interviewprep.interview.submission.service.SubmissionService;
import com.interviewprep.interview.submission.service.SubmissionViews.SubmissionView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Run & Submit")
@RestController
public class SubmissionController {

    private final SubmissionService submissions;

    public SubmissionController(SubmissionService submissions) {
        this.submissions = submissions;
    }

    @Operation(summary = "Run against the sample tests (async: result arrives as SUBMISSION_RESULT)")
    @RateLimited(policy = "execution")
    @PostMapping("/api/coding-sessions/{id}/run")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionView run(@CurrentUserId UUID userId, @PathVariable UUID id, @Valid @RequestBody CodeBody body) {
        return submissions.enqueue(userId, id, body.code(), SubmissionType.RUN);
    }

    @Operation(summary = "Submit against all tests, hidden included (async)")
    @RateLimited(policy = "execution")
    @PostMapping("/api/coding-sessions/{id}/submit")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionView submit(@CurrentUserId UUID userId, @PathVariable UUID id, @Valid @RequestBody CodeBody body) {
        return submissions.enqueue(userId, id, body.code(), SubmissionType.SUBMIT);
    }

    @GetMapping("/api/coding-sessions/{id}/submissions")
    public List<SubmissionView> list(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return submissions.list(userId, id);
    }

    @Operation(summary = "One submission (polling fallback when the WebSocket is down)")
    @GetMapping("/api/coding-sessions/{id}/submissions/{submissionId}")
    public SubmissionView get(@CurrentUserId UUID userId, @PathVariable UUID id, @PathVariable UUID submissionId) {
        return submissions.get(userId, id, submissionId);
    }

    @Operation(summary = "Retry a FAILED run (same submission id: idempotent end to end)")
    @RateLimited(policy = "execution")
    @PostMapping("/api/coding-sessions/{id}/submissions/{submissionId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionView retry(@CurrentUserId UUID userId, @PathVariable UUID id, @PathVariable UUID submissionId) {
        return submissions.retry(userId, id, submissionId);
    }

    @Operation(summary = "Admin: validate a problem by running its reference solution on every test")
    @PostMapping("/api/admin/problems/{problemId}/validate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, UUID> validate(@CurrentUserId UUID adminId, @PathVariable UUID problemId) {
        return Map.of("submissionId", submissions.validateProblem(adminId, problemId));
    }

    public record CodeBody(@NotNull String code) {
    }
}
