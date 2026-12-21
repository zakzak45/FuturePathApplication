package com.futurepath.service;

import com.futurepath.entity.PasswordResetToken;
import com.futurepath.entity.User;
import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.validation.StudentInputValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;
    private static final long TOKEN_LIFETIME_MINUTES = 30;
    private static final String INVALID_LINK_MESSAGE =
            "This reset link is invalid or has expired. Request a new one.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Optional<User> userResult = userRepository.findByEmailIgnoreCase(email.trim());
        if (userResult.isEmpty()) {
            return;
        }
        User user = userResult.get();
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        tokenRepository.deleteAllByExpiresAtBefore(now);
        tokenRepository.deleteAllByUserId(user.getId());

        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        PasswordResetToken record = new PasswordResetToken();
        record.setUserId(user.getId());
        record.setTokenHash(hashToken(token));
        record.setExpiresAt(now.plusMinutes(TOKEN_LIFETIME_MINUTES));
        record.setCreatedAt(now);
        tokenRepository.save(record);

        String resetLink = frontendUrl.replaceAll("/+$", "")
                + "/reset-password?token=" + token;
        emailService.sendPasswordResetEmail(user.getEmail(), resetLink);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        StudentInputValidator.validatePassword(newPassword);
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(INVALID_LINK_MESSAGE);
        }

        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken record = tokenRepository.findByTokenHash(hashToken(token.trim()))
                .filter(candidate -> candidate.getUsedAt() == null)
                .filter(candidate -> candidate.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new IllegalArgumentException(INVALID_LINK_MESSAGE));

        User user = userRepository.findById(record.getUserId())
                .orElseThrow(() -> new IllegalArgumentException(INVALID_LINK_MESSAGE));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        record.setUsedAt(now);
        tokenRepository.save(record);
        sessionRepository.deleteAllByUserId(user.getId());
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
