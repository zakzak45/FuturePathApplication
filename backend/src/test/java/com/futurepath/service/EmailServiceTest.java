package com.futurepath.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailServiceTest {

    @Test
    void buildsVerificationAndResetLinksFromTheConfiguredDeploymentOrigin() {
        EmailService emailService = emailService("https://futurepathapplication-web.onrender.com/", "prod");

        emailService.validateEmailConfiguration();

        assertEquals(
                "https://futurepathapplication-web.onrender.com/verify-email?token=raw-token",
                emailService.verificationUrl("raw-token"));
        assertEquals(
                "https://futurepathapplication-web.onrender.com/reset-password?token=raw-token",
                emailService.passwordResetUrl("raw-token"));
        assertFalse(emailService.isEmailConfigured());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "http://futurepathapplication-web.onrender.com",
            "https://localhost:3000",
            "https://127.0.0.1:3000",
            "https://preview.localhost"
    })
    void rejectsMissingInsecureOrLocalhostFrontendOriginsInProduction(String frontendUrl) {
        EmailService emailService = emailService(frontendUrl, "prod");

        assertThrows(IllegalStateException.class, emailService::validateEmailConfiguration);
    }

    @Test
    void permitsLocalhostForDevelopment() {
        EmailService emailService = emailService("http://localhost:3000", "dev");

        emailService.validateEmailConfiguration();

        assertEquals("http://localhost:3000/verify-email", emailService.verificationPageUrl());
    }

    private EmailService emailService(String frontendUrl, String profile) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profile);
        return new EmailService(
                null,
                "",
                "no-reply@example.test",
                "FuturePath",
                frontendUrl,
                environment);
    }
}
