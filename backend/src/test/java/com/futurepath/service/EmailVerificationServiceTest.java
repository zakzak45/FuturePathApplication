package com.futurepath.service;

import com.futurepath.entity.EmailVerificationToken;
import com.futurepath.entity.User;
import com.futurepath.exception.ApiException;
import com.futurepath.repository.EmailVerificationTokenRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationTokenRepository tokenRepository;

    private FakeEmailService emailService;
    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        emailService = new FakeEmailService(new MockEnvironment());
        service = new EmailVerificationService(userRepository, tokenRepository, emailService, 24);
    }

    @Test
    void issuesAHashOnlySingleUseTokenAndEmailsTheRawToken() {
        User user = user();
        user.setEmailVerified(false);
        when(tokenRepository.save(any(EmailVerificationToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertNull(service.issueVerification(user, false));

        ArgumentCaptor<EmailVerificationToken> saved = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokenRepository).save(saved.capture());
        EmailVerificationToken token = saved.getValue();
        assertNotNull(token.getTokenHash());
        assertEquals(44, token.getTokenHash().length());
        assertTrue(token.getExpiresAt().isAfter(LocalDateTime.now()));
        verify(tokenRepository).deleteAllByUserId(user.getId());

        assertEquals(1, emailService.sentTokens.size());
        String rawToken = emailService.sentTokens.get(0);
        assertEquals(43, rawToken.length());
        assertNotEquals(rawToken, token.getTokenHash());
        assertFalse(token.getTokenHash().contains(rawToken));
        assertEquals("verification", emailService.sentKinds.get(0));
    }

    @Test
    void returnsLocalVerificationLinkOnlyWhenExplicitlyEnabledWithoutMailInDevelopment() {
        User user = user();
        ReflectionTestUtils.setField(emailService, "exposeVerificationLinkInDevelopment", true);
        when(tokenRepository.save(any(EmailVerificationToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        String link = service.issueVerification(user, false);

        assertNotNull(link);
        assertTrue(link.startsWith("https://futurepath.test/verify-email?token="));
    }

    @Test
    void neverReturnsLocalVerificationLinkInProduction() {
        MockEnvironment productionEnvironment = new MockEnvironment();
        productionEnvironment.setActiveProfiles("prod");
        emailService = new FakeEmailService(productionEnvironment);
        ReflectionTestUtils.setField(emailService, "exposeVerificationLinkInDevelopment", true);
        service = new EmailVerificationService(userRepository, tokenRepository, emailService, 24);
        when(tokenRepository.save(any(EmailVerificationToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertNull(service.issueVerification(user(), false));
    }

    @Test
    void verifiesAValidTokenOnceAndRejectsReuse() {
        User user = user();
        user.setEmailVerified(false);
        String rawToken = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQ";
        EmailVerificationToken record = token(user.getId(), hash(rawToken), LocalDateTime.now().plusHours(1));
        when(tokenRepository.findByTokenHash(hash(rawToken))).thenReturn(Optional.of(record));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        service.verifyEmail(rawToken);

        assertTrue(user.getEmailVerified());
        assertNotNull(record.getUsedAt());
        verify(userRepository).save(user);
        verify(tokenRepository).save(record);
    }

    @Test
    void rejectsExpiredTokensAndSendsExpiredNotice() {
        User user = user();
        user.setEmailVerified(false);
        String rawToken = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQ";
        EmailVerificationToken record = token(user.getId(), hash(rawToken), LocalDateTime.now().minusMinutes(1));
        when(tokenRepository.findByTokenHash(hash(rawToken))).thenReturn(Optional.of(record));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        ApiException exception = assertThrows(ApiException.class, () -> service.verifyEmail(rawToken));

        assertEquals("VERIFICATION_TOKEN_EXPIRED", exception.getCode());
        assertFalse(user.getEmailVerified());
        verify(tokenRepository, never()).save(record);
        assertEquals("expired", emailService.sentKinds.get(0));
    }

    @Test
    void rejectsUnknownAndReusedTokens() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());
        ApiException unknown = assertThrows(ApiException.class,
                () -> service.verifyEmail("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQ"));
        assertEquals("INVALID_VERIFICATION_TOKEN", unknown.getCode());

        String rawToken = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQ";
        EmailVerificationToken used = token(5L, hash(rawToken), LocalDateTime.now().plusHours(1));
        used.setUsedAt(LocalDateTime.now().minusMinutes(5));
        when(tokenRepository.findByTokenHash(hash(rawToken))).thenReturn(Optional.of(used));
        ApiException reused = assertThrows(ApiException.class, () -> service.verifyEmail(rawToken));
        assertEquals("INVALID_VERIFICATION_TOKEN", reused.getCode());
    }

    @Test
    void resendIsSilentForUnknownAndVerifiedAccountsButRotatesForUnverified() {
        User verified = user();
        verified.setEmailVerified(true);
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("verified@example.com")).thenReturn(Optional.of(verified));

        service.resendVerification("missing@example.com");
        service.resendVerification("verified@example.com");
        assertTrue(emailService.sentKinds.isEmpty());
        verify(tokenRepository, never()).save(any());

        User unverified = user();
        unverified.setEmail("@".isEmpty() ? "" : "unverified@example.com");
        unverified.setEmailVerified(false);
        when(userRepository.findByEmailIgnoreCase("unverified@example.com")).thenReturn(Optional.of(unverified));
        when(tokenRepository.save(any(EmailVerificationToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.resendVerification("unverified@example.com");

        assertEquals("resend", emailService.sentKinds.get(0));
        assertEquals(unverified.getEmail(), emailService.recipients.get(0));
        assertNull(unverified.getEmailVerifiedAt());
    }

    private User user() {
        User user = new User();
        user.setId(5L);
        user.setEmail("verified@example.com");
        user.setName("Test Student");
        user.setIsActive(true);
        user.setEmailVerified(true);
        return user;
    }

    private EmailVerificationToken token(Long userId, String hash, LocalDateTime expiresAt) {
        EmailVerificationToken record = new EmailVerificationToken();
        record.setUserId(userId);
        record.setTokenHash(hash);
        record.setExpiresAt(expiresAt);
        record.setCreatedAt(LocalDateTime.now().minusHours(1));
        return record;
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
