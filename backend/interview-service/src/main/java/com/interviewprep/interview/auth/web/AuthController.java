package com.interviewprep.interview.auth.web;

import com.interviewprep.interview.auth.service.AuthService;
import com.interviewprep.interview.auth.service.AuthService.AuthResult;
import com.interviewprep.interview.auth.web.dto.AuthDtos.AuthResponse;
import com.interviewprep.interview.auth.web.dto.AuthDtos.LoginRequest;
import com.interviewprep.interview.auth.web.dto.AuthDtos.RegisterRequest;
import com.interviewprep.interview.auth.web.dto.AuthDtos.UserView;
import com.interviewprep.interview.common.ratelimit.RateLimited;
import com.interviewprep.interview.common.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Create an account and get an access token")
    @RateLimited(policy = "login")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return toResponse(authService.register(request.email(), request.password(), request.name()));
    }

    @Operation(summary = "Log in and get an access token")
    @RateLimited(policy = "login")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return toResponse(authService.login(request.email(), request.password()));
    }

    @Operation(summary = "The current user")
    @GetMapping("/me")
    public UserView me(@CurrentUserId UUID userId) {
        return UserView.from(authService.get(userId));
    }

    private static AuthResponse toResponse(AuthResult result) {
        return new AuthResponse(result.accessToken().value(), result.accessToken().expiresAt(),
                UserView.from(result.user()));
    }
}
