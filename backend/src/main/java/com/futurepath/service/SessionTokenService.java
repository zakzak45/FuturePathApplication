package com.futurepath.service;

import com.futurepath.entity.AuthSession;
import com.futurepath.entity.User;
import com.futurepath.repository.AuthSessionRepository;
import lombok.RequiredArgsConstructor;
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
public class SessionTokenService {

    private static final int TOKEN_BYTES = 32;
    private static final long SESSION_HOURS = 8;

    private final AuthSessionRepository sessionRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public IssuedSession issue(User user, Long studentId) {
        LocalDateTime now = LocalDateTime.now();
        sessionRepository.deleteAllByExpiresAtBefore(now);

        byte[] randomToken = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomToken);
        String accessToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomToken);
        LocalDateTime expiresAt = now.plusHours(SESSION_HOURS);

        AuthSession session = new AuthSession();
        session.setTokenHash(hashToken(accessToken));
        session.setUserId(user.getId());
        session.setStudentId(studentId);
        session.setExpiresAt(expiresAt);
        session.setCreatedAt(now);
        sessionRepository.save(session);

        return new IssuedSession(accessToken, expiresAt);
    }

    @Transactional(readOnly = true)
    public Optional<AuthSession> findValidSession(String accessToken) {
        if (!isAccessTokenFormatValid(accessToken)) {
            return Optional.empty();
        }
        return sessionRepository.findByTokenHashAndExpiresAtAfter(
                hashToken(accessToken), LocalDateTime.now());
    }

    @Transactional
    public void revoke(String accessToken) {
        if (isAccessTokenFormatValid(accessToken)) {
            sessionRepository.deleteByTokenHash(hashToken(accessToken));
        }
    }

    private String hashToken(String accessToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(accessToken.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private boolean isAccessTokenFormatValid(String accessToken) {
        if (accessToken == null || accessToken.length() != 43) {
            return false;
        }
        return accessToken.chars().allMatch(character ->
                (character >= 'A' && character <= 'Z')
                        || (character >= 'a' && character <= 'z')
                        || (character >= '0' && character <= '9')
                        || character == '-'
                        || character == '_');
    }

    public record IssuedSession(String accessToken, LocalDateTime expiresAt) {}
}
