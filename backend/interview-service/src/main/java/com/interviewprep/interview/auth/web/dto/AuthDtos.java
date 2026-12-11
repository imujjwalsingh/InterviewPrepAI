package com.interviewprep.interview.auth.web.dto;

import com.interviewprep.interview.auth.domain.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Size(max = 100) String name) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record UserView(UUID id, String email, String name, String role) {

        public static UserView from(User user) {
            return new UserView(user.getId(), user.getEmail(), user.getName(), user.getRole().name());
        }
    }

    public record AuthResponse(String accessToken, Instant expiresAt, UserView user) {
    }
}
