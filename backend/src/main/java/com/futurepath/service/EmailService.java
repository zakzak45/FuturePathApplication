package com.futurepath.service;

import com.futurepath.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;

@Service
@Slf4j
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailHost;
    private final String fromAddress;
    private final Environment environment;
    private boolean emailConfigured = false;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:no-reply@futurepath.co.za}") String fromAddress,
            Environment environment) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.fromAddress = fromAddress;
        this.environment = environment;
    }

    @PostConstruct
    public void validateEmailConfiguration() {
        if (mailHost == null || mailHost.isBlank()) {
            log.warn("Email configuration is missing: spring.mail.host (MAIL_HOST) is not set. "
                    + "Password reset links can only be logged in development.");
            emailConfigured = false;
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("JavaMailSender bean is not available. Check spring-boot-starter-mail configuration.");
            emailConfigured = false;
            return;
        }

        emailConfigured = true;
        log.info("Email service is configured and ready to send.");
    }

    public boolean isEmailConfigured() {
        return emailConfigured;
    }

    private boolean isProduction() {
        return environment.acceptsProfiles(Profiles.of("prod", "production"));
    }

    public void sendPasswordResetEmail(String recipient, String resetLink) {
        if (!emailConfigured) {
            if (!isProduction()) {
                log.warn("Email is not configured (development mode). Password reset link for {}: {}",
                        maskEmail(recipient), resetLink);
                return;
            }
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "EMAIL_NOT_CONFIGURED",
                    "Email sending is not configured. Ask the administrator to set MAIL_HOST, MAIL_USERNAME and MAIL_PASSWORD.");
        }

        if (recipient == null || recipient.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MISSING_EMAIL",
                    "The account has no email address to send the reset link to.");
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_NOT_CONFIGURED",
                    "The mail service is unavailable. Try again later.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject("Reset your FuturePath password");
        message.setText("""
                Hello,

                We received a request to reset your FuturePath password.

                Open this link to choose a new password:
                %s

                This link expires in 30 minutes and can be used once.
                If you did not ask for a reset, you can ignore this email.

                FuturePath Applications
                """.formatted(resetLink));

        try {
            mailSender.send(message);
            log.info("Password reset email sent successfully to: {}", maskEmail(recipient));
        } catch (MailException exception) {
            log.error("Failed to send password reset email to {}: {}", maskEmail(recipient), exception.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EMAIL_SEND_FAILED",
                    "We could not send the password reset email. Try again later.");
        }
    }

    public void sendApplicationUpdateEmail(String recipient, String subject, String body) {
        if (!emailConfigured) {
            log.debug("Email is not configured. Application update email was not sent to: {}", maskEmail(recipient));
            return;
        }

        if (recipient == null || recipient.isBlank()) return;

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("Mail sender is unavailable. Application update email was not sent to {}.", maskEmail(recipient));
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
            log.info("Application update email sent to: {}", maskEmail(recipient));
        } catch (MailException exception) {
            log.error("Failed to send application update email to {}: {}", maskEmail(recipient), exception.getMessage());
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return email;
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) return email;
        return email.charAt(0) + "***@" + email.substring(atIndex + 1);
    }
}
