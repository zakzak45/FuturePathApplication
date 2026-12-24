package com.futurepath.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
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
    private boolean emailConfigured = false;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:no-reply@futurepath.co.za}") String fromAddress) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.fromAddress = fromAddress;
    }

    @PostConstruct
    public void validateEmailConfiguration() {
        if (mailHost == null || mailHost.isBlank()) {
            log.error("CRITICAL: Email configuration is missing! spring.mail.host is not set.");
            log.error("Password reset emails WILL NOT BE SENT in production.");
            log.error("Set MAIL_HOST environment variable before deploying.");
            emailConfigured = false;
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("CRITICAL: JavaMailSender bean is not available!");
            log.error("Check spring-boot-starter-mail dependency and SMTP configuration.");
            emailConfigured = false;
            return;
        }

        emailConfigured = true;
        log.info("✓ Email service is properly configured and ready to send.");
    }

    public boolean isEmailConfigured() {
        return emailConfigured;
    }

    public void sendPasswordResetEmail(String recipient, String resetLink) {
        if (!emailConfigured) {
            String error = "Email service is not configured. Password reset cannot be sent to " + maskEmail(recipient);
            log.error(error);
            throw new IllegalStateException(error);
        }

        if (recipient == null || recipient.isBlank()) {
            log.warn("Attempted to send password reset email to empty recipient");
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            String error = "Mail sender is unavailable. Cannot send password reset email.";
            log.error(error);
            throw new IllegalStateException(error);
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
            log.info("✓ Password reset email sent successfully to: {}", maskEmail(recipient));
        } catch (MailException exception) {
            log.error("Failed to send password reset email to {}: {}", maskEmail(recipient), exception.getMessage());
            throw new IllegalStateException("Failed to send password reset email: " + exception.getMessage(), exception);
        }
    }

    public void sendApplicationUpdateEmail(String recipient, String subject, String body) {
        if (!emailConfigured) {
            log.warn("Email is not configured. Application update would not be sent to: {}", maskEmail(recipient));
            return;  // Non-critical, just log and continue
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
            log.info("✓ Application update email sent to: {}", maskEmail(recipient));
        } catch (MailException exception) {
            log.error("Failed to send application update email to {}: {}", maskEmail(recipient), exception.getMessage());
            // Don't throw for non-critical emails
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return email;
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) return email;
        return email.charAt(0) + "***@" + email.substring(atIndex + 1);
    }
}
