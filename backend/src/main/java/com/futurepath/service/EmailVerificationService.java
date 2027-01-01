package com.futurepath.service;

import com.futurepath.entity.EmailVerificationToken;
import com.futurepath.entity.User;
import com.futurepath.exception.ApiException;
import com.futurepath.repository.EmailVerificationTokenRepository;
import com.futurepath.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;

/**
 * Issues, validates and revokes single-use email verification tokens.
 * Raw tokens are never stored or logged; only a SHA-256 hash is persisted.
 */
@Service
@Slf4j
public class EmailVerificationService {

    private static final int TOKEN_BYTES = 32;
    private static final String INVALID_TOKEN_MESSAGE =
            "This verification link is invalid or has already been used. Request a new verification email.";

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final long tokenTtlHours;

    public EmailVerificationService(
            UserRepository userRepository,
            EmailVerificationTokenRepository tokenRepository,
            EmailService emailService,
            @Value("${app.email-verification.token-ttl-hours:24}") long tokenTtlHours) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.emailService = emailService;
        this.tokenTtlHours = tokenTtlHours;
    }

    /**
     * Replaces any earlier token for the user, stores the new hash and emails the raw token.
     * Returns the URL only when the explicit local-development fallback is enabled.
     */
    @Transactional
    public String issueVerification(User user, boolean resend) {
        tokenRepository.deleteAllByUserId(user.getId());
        LocalDateTime now = LocalDateTime.now();
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        EmailVerificationToken record = new EmailVerificationToken();
        record.setUserId(user.getId());
        record.setTokenHash(hashToken(rawToken));
        record.setCreatedAt(now);
        record.setExpiresAt(now.plusHours(tokenTtlHours));
        tokenRepository.save(record);

        String url = emailService.verificationUrl(rawToken);
        if (resend) {
            emailService.sendVerificationResentEmail(user.getEmail(), user.getName(), url);
        } else {
            emailService.sendVerificationEmail(user.getEmail(), user.getName(), url);
        }
        return emailService.shouldExposeLocalVerificationLink() ? url : null;
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        String token = rawToken == null ? "" : rawToken.trim();
        if (!isTokenFormatValid(token)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", INVALID_TOKEN_MESSAGE);
        }

        EmailVerificationToken record = tokenRepository.findByTokenHash(hashToken(token))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", INVALID_TOKEN_MESSAGE));

        if (record.getUsedAt() != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", INVALID_TOKEN_MESSAGE);
        }

        LocalDateTime now = LocalDateTime.now();
        if (!record.getExpiresAt().isAfter(now)) {
            User user = userRepository.findById(record.getUserId()).orElse(null);
            if (user != null && !Boolean.TRUE.equals(user.getEmailVerified())) {
                emailService.sendVerificationExpiredEmail(
                        user.getEmail(), user.getName(), emailService.verificationPageUrl());
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "VERIFICATION_TOKEN_EXPIRED",
                    "This verification link has expired. Request a new verification email and use the new link.");
        }

        User user = userRepository.findById(record.getUserId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", INVALID_TOKEN_MESSAGE));

        record.setUsedAt(now);
        tokenRepository.save(record);

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            return;
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE",
                    "This account is inactive. Contact a FuturePath administrator.");
        }
        user.setEmailVerified(true);
        user.setEmailVerifiedAt(now);
        userRepository.save(user);
        tokenRepository.deleteAllByUserId(user.getId());
        log.info("Email verified for user id {}", user.getId());
    }

    /**
     * Always behaves the same for unknown, verified and unverified addresses to
     * prevent account enumeration. Only unverified existing accounts receive mail.
     */
    @Transactional
    public String resendVerification(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return null;
        }
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Optional<User> user = userRepository.findByEmailIgnoreCase(email);
        if (user.isEmpty()
                || !Boolean.TRUE.equals(user.get().getIsActive())
                || Boolean.TRUE.equals(user.get().getEmailVerified())) {
            return null;
        }
        return issueVerification(user.get(), true);
    }

    @Scheduled(fixedDelay = 3_600_000L)
    @Transactional
    public void purgeExpiredTokens() {
        long removed = tokenRepository.deleteAllByExpiresAtBefore(LocalDateTime.now());
        if (removed > 0) {
            log.info("Purged {} expired email verification tokens", removed);
        }
    }

    private boolean isTokenFormatValid(String token) {
        if (token == null || token.length() != 43) {
            return false;
        }
        return token.chars().allMatch(character ->
                (character >= 'A' && character <= 'Z')
                        || (character >= 'a' && character <= 'z')
                        || (character >= '0' && character <= '9')
                        || character == '-'
                        || character == '_');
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
