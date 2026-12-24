package com.futurepath.service;

import com.futurepath.entity.PasswordResetToken;
import com.futurepath.entity.User;
import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.validation.StudentInputValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;
    private static final long TOKEN_LIFETIME_MINUTES = 30;
    private static final long RESPONSE_TIME_BUFFER_MS = 500;
    private static final String INVALID_LINK_MESSAGE =
            "This reset link is invalid or has expired. Request a new one.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Random timing = new Random();

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Transactional
    public void requestPasswordReset(String email) {
        long startTime = System.currentTimeMillis();
        
        try {
            if (email == null || email.isBlank()) {
                throw new IllegalArgumentException("Email address is required");
            }

            Optional<User> userResult = userRepository.findByEmailIgnoreCase(email.trim());
            if (userResult.isEmpty()) {
                // User not found - still apply timing delay to prevent enumeration
                return;
            }

            User user = userResult.get();
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                // User exists but inactive - still apply timing delay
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
            
            // This will throw if email not configured (not silently skip)
            emailService.sendPasswordResetEmail(user.getEmail(), resetLink);
            
            log.info("✓ Password reset requested for user (token created)");
            
        } finally {
            // Normalize response time to prevent timing attacks (brute force enumeration)
            long elapsedMs = System.currentTimeMillis() - startTime;
            long bufferMs = Math.max(0, RESPONSE_TIME_BUFFER_MS - elapsedMs);
            
            // Add random jitter ±50ms for additional protection
            bufferMs += timing.nextLong(-50, 50);

            if (bufferMs > 0) {
                try {
                    Thread.sleep(bufferMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.debug("Timing buffer interrupted");
                }
            }
        }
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
        
        log.info("✓ Password reset completed for user");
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
