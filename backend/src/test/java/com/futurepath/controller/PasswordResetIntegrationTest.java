package com.futurepath.controller;

import com.futurepath.entity.PasswordResetToken;
import com.futurepath.entity.User;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PasswordResetIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void forgotPasswordSucceedsWhenTheUserHasSeveralStoredTokens() throws Exception {
        User user = createActiveUser();

        // Older releases could leave more than one row per user. This used to throw
        // IncorrectResultSizeDataAccessException and return HTTP 500.
        saveToken(user, "first-token", LocalDateTime.now().minusMinutes(5), LocalDateTime.now().plusMinutes(30));
        saveToken(user, "second-token", LocalDateTime.now(), LocalDateTime.now().plusMinutes(30));

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void forgotPasswordReturnsTheSameGenericResponseForUnknownEmails() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody-" + UUID.randomUUID() + "@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void resetPasswordValidatesTheTokenAndReplacesThePassword() throws Exception {
        User user = createActiveUser();
        String rawToken = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";
        saveToken(user, rawToken, LocalDateTime.now(), LocalDateTime.now().plusMinutes(30));

        // Invalid token format is rejected with 400.
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"not-a-token\",\"newPassword\":\"NewPassword123\"}"))
                .andExpect(status().isBadRequest());

        // Reusing the current password is rejected with 400.
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"Password123\"}"))
                .andExpect(status().isBadRequest());

        // A valid token resets the password.
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"NewPassword123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        User updated = userRepository.findById(user.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("NewPassword123", updated.getPassword()));
        assertFalse(passwordEncoder.matches("Password123", updated.getPassword()));
        assertTrue(tokenRepository.findAllByUserId(user.getId()).isEmpty());

        // The used token cannot be used again.
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"AnotherPassword123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resetPasswordRejectsExpiredTokens() throws Exception {
        User user = createActiveUser();
        String rawToken = "expiredtokenabcdefghijklmnopqrstuvwxyz012345";
        saveToken(user, rawToken, LocalDateTime.now().minusHours(2), LocalDateTime.now().minusMinutes(1));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"NewPassword123\"}"))
                .andExpect(status().isBadRequest());

        User unchanged = userRepository.findById(user.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("Password123", unchanged.getPassword()));
    }

    private User createActiveUser() {
        String email = "reset-" + UUID.randomUUID() + "@example.com";
        User user = new User();
        user.setEmail(email);
        user.setName("Reset Test Student");
        user.setPassword(passwordEncoder.encode("Password123"));
        user.setRole(User.UserRole.STUDENT);
        user.setIsActive(true);
        user.setEmailVerified(true);
        User saved = userRepository.save(user);
        assertNotNull(saved.getId());
        return saved;
    }

    private void saveToken(User user, String rawToken, LocalDateTime createdAt, LocalDateTime expiresAt) {
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(user.getId());
        token.setTokenHash(sha256(rawToken));
        token.setCreatedAt(createdAt);
        token.setExpiresAt(expiresAt);
        tokenRepository.save(token);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
