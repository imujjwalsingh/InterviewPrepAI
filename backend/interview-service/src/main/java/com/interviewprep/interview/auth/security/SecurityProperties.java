package com.interviewprep.interview.auth.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("interviewprep.security")
public record SecurityProperties(Jwt jwt, Cors cors) {

    public record Jwt(String secret, String issuer, Duration accessTokenTtl) {

        public Jwt {
            // HS256 needs a key of at least 256 bits; fail at startup instead of signing with a weak key.
            if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalStateException("interviewprep.security.jwt.secret (JWT_SECRET) must be at least 32 bytes");
            }
        }
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
