package com.interviewprep.interview.auth.service;

import com.interviewprep.interview.auth.domain.Role;
import com.interviewprep.interview.auth.domain.User;
import com.interviewprep.interview.auth.repository.UserRepository;
import com.interviewprep.interview.auth.security.JwtTokenService;
import com.interviewprep.interview.auth.security.JwtTokenService.AccessToken;
import com.interviewprep.interview.common.error.ConflictException;
import com.interviewprep.interview.common.error.NotFoundException;
import com.interviewprep.interview.common.error.UnauthorizedException;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    /** Compared against when the email is unknown, so "no such user" takes as long as "wrong password". */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    @Transactional
    public AuthResult register(String email, String password, String name) {
        String normalized = normalizeEmail(email);
        if (userRepository.existsByEmail(normalized)) {
            throw new ConflictException("EMAIL_TAKEN", "An account with this email already exists");
        }
        User user = userRepository.save(new User(normalized, passwordEncoder.encode(password), name.strip(), Role.USER));
        return new AuthResult(jwtTokenService.issueAccessToken(user), user);
    }

    @Transactional
    public AuthResult login(String email, String password) {
        Optional<User> found = userRepository.findByEmail(normalizeEmail(email));
        String storedHash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(password, storedHash);
        if (found.isEmpty() || !matches) {
            // Same message for both cases: don't reveal which emails are registered.
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Invalid email or password");
        }
        User user = found.get();
        if (passwordEncoder.upgradeEncoding(storedHash)) {
            user.changePasswordHash(passwordEncoder.encode(password));
        }
        return new AuthResult(jwtTokenService.issueAccessToken(user), user);
    }

    @Transactional(readOnly = true)
    public User get(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public record AuthResult(AccessToken accessToken, User user) {
    }
}
