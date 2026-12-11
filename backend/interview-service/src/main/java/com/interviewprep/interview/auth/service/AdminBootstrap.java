package com.interviewprep.interview.auth.service;

import com.interviewprep.interview.auth.domain.Role;
import com.interviewprep.interview.auth.domain.User;
import com.interviewprep.interview.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the admin account from configuration on first start (problem bank management needs one). */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${interviewprep.admin.email:}") String email, @Value("${interviewprep.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        String normalized = AuthService.normalizeEmail(email);
        if (!userRepository.existsByEmail(normalized)) {
            userRepository.save(new User(normalized, passwordEncoder.encode(password), "Admin", Role.ADMIN));
            log.info("Created admin account {}", normalized);
        }
    }
}
