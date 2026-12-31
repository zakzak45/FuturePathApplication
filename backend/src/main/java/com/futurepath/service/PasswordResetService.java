package com.futurepath.service;

import com.futurepath.entity.PasswordResetToken;
import com.futurepath.entity.User;
import com.futurepath.exception.ApiException;
import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.validation.StudentInputValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;
    private static final long TOKEN_LIFETIME_MINUTES = 30;
    // Minimum gap between reset emails for the same account to limit mail flooding.
    private static final long RESEND_COOLDOWN_SECONDS = 60;
    private static final String INVALID_LINK_MESSAGE =
            "This reset link is invalid, has already been used, or has expired. Request a new one.";
    private static final String PASSWORD_REUSE_MESSAGE =
            "Your new password must be different from your old password.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email address is required");
        }

        User user = userRepository.findByEmailIgnoreCase(email.trim()).orElse(null);
        // Do not reveal whether an email exists or whether the account is active.
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            log.info("Password reset requested for an unknown or inactive account. No email sent.");
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        // Silently ignore repeat requests inside the cooldown. The response stays generic.
        boolean recentlyIssued = tokenRepository.findByUserId(user.getId())
                .map(existing -> existing.getCreatedAt() != null
                        && existing.getCreatedAt().isAfter(now.minusSeconds(RESEND_COOLDOWN_SECONDS)))
                .orElse(false);
        if (recentlyIssued) {
            log.info("Password reset request ignored during cooldown for user id {}", user.getId());
            return;
        }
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

        String resetLink = emailService.passwordResetUrl(token);

        emailService.sendPasswordResetEmail(user.getEmail(), user.getName(), resetLink);
        log.info("Password reset requested and processed for user id {}", user.getId());
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        StudentInputValidator.validatePassword(newPassword);
        if (token == null || token.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", INVALID_LINK_MESSAGE);
        }

        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken record = tokenRepository.findByTokenHash(hashToken(token.trim()))
                .filter(candidate -> candidate.getUsedAt() == null)
                .filter(candidate -> candidate.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", INVALID_LINK_MESSAGE));

        User user = userRepository.findById(record.getUserId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", INVALID_LINK_MESSAGE));

        if (user.getPassword() != null && passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_REUSE", PASSWORD_REUSE_MESSAGE);
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        record.setUsedAt(now);
        tokenRepository.save(record);
        // Invalidate every other outstanding reset token for this account.
        tokenRepository.deleteAllByUserId(user.getId());
        // Revoke existing sessions after a password change.
        sessionRepository.deleteAllByUserId(user.getId());
        log.info("Password reset completed for user id {}", user.getId());
    }

    @Scheduled(fixedDelay = 3_600_000L)
    @Transactional
    public void purgeExpiredTokens() {
        long removed = tokenRepository.deleteAllByExpiresAtBefore(LocalDateTime.now());
        if (removed > 0) {
            log.info("Purged {} expired password reset tokens", removed);
        }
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
