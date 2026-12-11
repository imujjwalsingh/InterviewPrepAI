package com.interviewprep.interview.interviewer.web;

import com.interviewprep.interview.common.ratelimit.RateLimited;
import com.interviewprep.interview.common.security.CurrentUserId;
import com.interviewprep.interview.interviewer.hint.HintService;
import com.interviewprep.interview.interviewer.hint.HintService.HintView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Hints")
@RestController
public class HintController {

    private final HintService hints;

    public HintController(HintService hints) {
        this.hints = hints;
    }

    @Operation(summary = "Take the next hint level (1-3); each level lowers the problem-solving score")
    @RateLimited(policy = "chat")
    @PostMapping("/api/coding-sessions/{id}/hint")
    public HintView hint(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return hints.requestHint(userId, id);
    }
}
