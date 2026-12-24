package com.futurepath.service;

import com.futurepath.entity.PasswordResetToken;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.exception.ApiException;
import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.validation.StudentInputValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
    private static final long SMS_CODE_LIFETIME_MINUTES = 10;
    private static final int MAX_SMS_CODE_ATTEMPTS = 5;
    private static final String SMS_HASH_PREFIX = "sms:";
    private static final String INVALID_LINK_MESSAGE =
            "This reset link is invalid, has already been used, or has expired. Request a new one.";
    private static final String INVALID_SMS_CODE_MESSAGE =
            "This SMS code is invalid, has already been used, or has expired. Request a new code.";
    private static final String PASSWORD_REUSE_MESSAGE =
            "Your new password must be different from your old password.";

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SmsService smsService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email address is required");
        }

        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ACCOUNT_NOT_FOUND",
                        "No account exists with this email address. Check the spelling or create an account."));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_INACTIVE",
                    "This account is inactive. Contact a FuturePath administrator.");
        }

        LocalDateTime now = LocalDateTime.now();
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

        ensurePasswordIsDifferent(newPassword, user);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        record.setUsedAt(now);
        tokenRepository.save(record);
        sessionRepository.deleteAllByUserId(user.getId());
        log.info("Password reset completed for user id {}", user.getId());
    }

    @Transactional
    public void requestSmsPasswordReset(String rawPhoneNumber) {
        String phoneNumber;
        try {
            phoneNumber = StudentInputValidator.normalizePhone(rawPhoneNumber, "Cellphone number");
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHONE_NUMBER", exception.getMessage());
        }
        User user = requireActiveUserForPhone(phoneNumber);

        LocalDateTime now = LocalDateTime.now();
        tokenRepository.deleteAllByUserId(user.getId());

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));

        PasswordResetToken record = new PasswordResetToken();
        record.setUserId(user.getId());
        record.setTokenHash(smsCodeHash(user.getId(), code));
        record.setExpiresAt(now.plusMinutes(SMS_CODE_LIFETIME_MINUTES));
        record.setAttempts(0);
        record.setCreatedAt(now);
        tokenRepository.save(record);

        smsService.sendPasswordResetCode(phoneNumber, code);
        log.info("SMS password reset code requested for user id {}", user.getId());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void resetPasswordWithSms(String rawPhoneNumber, String code, String newPassword) {
        String phoneNumber;
        try {
            phoneNumber = StudentInputValidator.normalizePhone(rawPhoneNumber, "Cellphone number");
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHONE_NUMBER", exception.getMessage());
        }
        StudentInputValidator.validatePassword(newPassword);

        User user = requireActiveUserForPhone(phoneNumber);
        LocalDateTime now = LocalDateTime.now();

        PasswordResetToken record = tokenRepository.findByUserId(user.getId())
                .filter(candidate -> candidate.getTokenHash() != null
                        && candidate.getTokenHash().startsWith(SMS_HASH_PREFIX))
                .filter(candidate -> candidate.getUsedAt() == null)
                .filter(candidate -> candidate.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "INVALID_RESET_CODE", INVALID_SMS_CODE_MESSAGE));

        int attempts = record.getAttempts() == null ? 0 : record.getAttempts();
        if (attempts >= MAX_SMS_CODE_ATTEMPTS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_RESET_ATTEMPTS",
                    "Too many incorrect SMS codes. Request a new code.");
        }

        if (code == null || code.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_CODE",
                    "Enter the 6-digit code from the SMS.");
        }

        String expectedHash = smsCodeHash(user.getId(), code.trim());
        if (!constantTimeEquals(expectedHash, record.getTokenHash())) {
            record.setAttempts(attempts + 1);
            tokenRepository.save(record);
            if (attempts + 1 >= MAX_SMS_CODE_ATTEMPTS) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_RESET_ATTEMPTS",
                        "Too many incorrect SMS codes. Request a new code.");
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_CODE",
                    "The SMS code is incorrect. Check the code and try again.");
        }

        ensurePasswordIsDifferent(newPassword, user);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        record.setUsedAt(now);
        tokenRepository.save(record);
        sessionRepository.deleteAllByUserId(user.getId());
        log.info("SMS password reset completed for user id {}", user.getId());
    }

    @Scheduled(fixedDelay = 3_600_000L)
    @Transactional
    public void purgeExpiredTokens() {
        long removed = tokenRepository.deleteAllByExpiresAtBefore(LocalDateTime.now());
        if (removed > 0) {
            log.info("Purged {} expired password reset tokens", removed);
        }
    }

    private User requireActiveUserForPhone(String phoneNumber) {
        Student student = studentRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "PHONE_NOT_FOUND",
                        "No account exists with this cellphone number. Check the number or create an account."));
        User user = userRepository.findByEmailIgnoreCase(student.getEmail())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ACCOUNT_NOT_FOUND",
                        "No account exists for this student profile. Contact a FuturePath administrator."));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_INACTIVE",
                    "This account is inactive. Contact a FuturePath administrator.");
        }
        return user;
    }

    private void ensurePasswordIsDifferent(String newPassword, User user) {
        if (user.getPassword() != null && passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_REUSE", PASSWORD_REUSE_MESSAGE);
        }
    }

    private String smsCodeHash(Long userId, String code) {
        return SMS_HASH_PREFIX + hashToken(userId + ":" + code);
    }

    private boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8));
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
