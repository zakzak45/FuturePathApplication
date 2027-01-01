package com.futurepath.service;

import com.futurepath.exception.ApiException;
import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Year;

/**
 * Central email service. All system mail uses the configured sender identity
 * (app.mail.from / app.mail.from-name) and SMTP settings from environment
 * variables. Templates live in src/main/resources/email/.
 */
@Service
@Slf4j
public class EmailService {

    private static final int SEND_ATTEMPTS = 2;
    private static final long RETRY_DELAY_MS = 1_000L;

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailHost;
    private final String fromAddress;
    private final String fromName;
    private final String frontendUrl;
    private final Environment environment;
    @Value("${app.email-verification.expose-link-in-dev:false}")
    private boolean exposeVerificationLinkInDevelopment;
    private boolean emailConfigured = false;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:no-reply@futurepath.co.za}") String fromAddress,
            @Value("${app.mail.from-name:FuturePath Applications}") String fromName,
            @Value("${app.frontend-url:http://localhost:3000}") String frontendUrl,
            Environment environment) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.fromAddress = fromAddress;
        this.fromName = fromName;
        this.frontendUrl = frontendUrl;
        this.environment = environment;
    }

    @PostConstruct
    public void validateEmailConfiguration() {
        if (mailHost == null || mailHost.isBlank()) {
            log.warn("Email configuration is missing: spring.mail.host (MAIL_HOST) is not set. "
                    + "Verification and reset emails cannot be sent.");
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

    public boolean shouldExposeLocalVerificationLink() {
        return exposeVerificationLinkInDevelopment && !emailConfigured && !isProduction();
    }

    private boolean isProduction() {
        return environment != null && environment.acceptsProfiles(Profiles.of("prod", "production"));
    }

    public String verificationUrl(String rawToken) {
        return frontendUrl.replaceAll("/+$", "") + "/verify-email?token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
    }

    public String verificationPageUrl() {
        return frontendUrl.replaceAll("/+$", "") + "/verify-email";
    }

    public String passwordResetUrl(String rawToken) {
        return frontendUrl.replaceAll("/+$", "") + "/reset-password?token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
    }

    /**
     * Sent asynchronously so registration is not blocked by SMTP latency.
     */
    @Async("emailTaskExecutor")
    public void sendVerificationEmail(String recipient, String displayName, String verificationUrl) {
        String safeName = displayName == null || displayName.isBlank() ? "there" : displayName.trim();
        String subject = "Verify your FuturePath email address";
        String html = renderTemplate("verification", "html",
                java.util.Map.of(
                        "name", escapeHtml(safeName),
                        "actionUrl", escapeHtml(verificationUrl),
                        "year", String.valueOf(Year.now().getValue())));
        String text = renderTemplate("verification", "txt",
                java.util.Map.of(
                        "name", safeName,
                        "actionUrl", verificationUrl,
                        "year", String.valueOf(Year.now().getValue())));
        sendHtmlWithRetry(recipient, subject, html, text, "verification");
    }

    @Async("emailTaskExecutor")
    public void sendVerificationResentEmail(String recipient, String displayName, String verificationUrl) {
        String safeName = displayName == null || displayName.isBlank() ? "there" : displayName.trim();
        String subject = "Your new FuturePath verification link";
        String html = renderTemplate("verification-resend", "html",
                java.util.Map.of(
                        "name", escapeHtml(safeName),
                        "actionUrl", escapeHtml(verificationUrl),
                        "year", String.valueOf(Year.now().getValue())));
        String text = renderTemplate("verification-resend", "txt",
                java.util.Map.of(
                        "name", safeName,
                        "actionUrl", verificationUrl,
                        "year", String.valueOf(Year.now().getValue())));
        sendHtmlWithRetry(recipient, subject, html, text, "verification resend");
    }

    @Async("emailTaskExecutor")
    public void sendVerificationExpiredEmail(String recipient, String displayName, String resumeUrl) {
        String safeName = displayName == null || displayName.isBlank() ? "there" : displayName.trim();
        String subject = "Your FuturePath verification link has expired";
        String html = renderTemplate("verification-expired", "html",
                java.util.Map.of(
                        "name", escapeHtml(safeName),
                        "actionUrl", escapeHtml(resumeUrl),
                        "year", String.valueOf(Year.now().getValue())));
        String text = renderTemplate("verification-expired", "txt",
                java.util.Map.of(
                        "name", safeName,
                        "actionUrl", resumeUrl,
                        "year", String.valueOf(Year.now().getValue())));
        sendHtmlWithRetry(recipient, subject, html, text, "verification expired");
    }

    /**
     * Password reset mail is sent on the caller thread so a real SMTP failure is
     * reported to the user instead of being silently lost. The raw token is never logged.
     */
    public void sendPasswordResetEmail(String recipient, String displayName, String resetLink) {
        if (!emailConfigured) {
            handleNotConfigured("password reset", recipient);
            return;
        }
        String safeName = displayName == null || displayName.isBlank() ? "there" : displayName.trim();
        String subject = "Reset your FuturePath password";
        String html = renderTemplate("password-reset", "html",
                java.util.Map.of(
                        "name", escapeHtml(safeName),
                        "actionUrl", escapeHtml(resetLink),
                        "year", String.valueOf(Year.now().getValue())));
        String text = renderTemplate("password-reset", "txt",
                java.util.Map.of(
                        "name", safeName,
                        "actionUrl", resetLink,
                        "year", String.valueOf(Year.now().getValue())));

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_NOT_CONFIGURED",
                    "The mail service is unavailable. Try again later.");
        }
        for (int attempt = 1; attempt <= SEND_ATTEMPTS; attempt++) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
                helper.setFrom(new InternetAddress(fromAddress, fromName));
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(text, html);
                mailSender.send(mimeMessage);
                log.info("Password reset email sent to: {}", maskEmail(recipient));
                return;
            } catch (MailException exception) {
                // Log the exception type and message only. Never log the recipient token or link.
                log.error("Failed to send password reset email to {} (attempt {}/{}): {}: {}",
                        maskEmail(recipient), attempt, SEND_ATTEMPTS,
                        exception.getClass().getSimpleName(), exception.getMessage());
                if (attempt < SEND_ATTEMPTS) {
                    sleepBeforeRetry();
                }
            } catch (jakarta.mail.MessagingException | java.io.UnsupportedEncodingException exception) {
                log.error("Could not build password reset email for {} ({}: {})",
                        maskEmail(recipient), exception.getClass().getSimpleName(), exception.getMessage());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "EMAIL_SEND_FAILED",
                        "We could not send the password reset email. Try again later.");
            } catch (RuntimeException exception) {
                log.error("Unexpected mail error while sending password reset email to {} ({}: {})",
                        maskEmail(recipient), exception.getClass().getSimpleName(), exception.getMessage());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "EMAIL_SEND_FAILED",
                        "We could not send the password reset email. Try again later.");
            }
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "EMAIL_SEND_FAILED",
                "We could not send the password reset email. Try again later.");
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

    private void handleNotConfigured(String purpose, String recipient) {
        if (!isProduction()) {
            log.warn("Email is not configured (development mode). {} email was not sent to: {}",
                    purpose, maskEmail(recipient));
            return;
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_NOT_CONFIGURED",
                "Email sending is not configured. Ask the administrator to set MAIL_HOST, MAIL_USERNAME and MAIL_PASSWORD.");
    }

    private void sendHtmlWithRetry(String recipient, String subject, String html, String text, String purpose) {
        if (recipient == null || recipient.isBlank()) {
            log.warn("Cannot send {} email: no recipient address.", purpose);
            return;
        }
        if (!emailConfigured) {
            // Never log verification or reset links. Log only that sending was skipped.
            log.warn("Email is not configured. {} email was not sent to: {}.", purpose, maskEmail(recipient));
            return;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("Mail sender is unavailable. {} email was not sent to {}.", purpose, maskEmail(recipient));
            return;
        }
        for (int attempt = 1; attempt <= SEND_ATTEMPTS; attempt++) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
                helper.setFrom(new InternetAddress(fromAddress, fromName));
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(text, html);
                mailSender.send(mimeMessage);
                log.info("{} email sent to: {}", capitalize(purpose), maskEmail(recipient));
                return;
            } catch (MailException | jakarta.mail.MessagingException | java.io.UnsupportedEncodingException exception) {
                log.error("Failed to send {} email to {} (attempt {}/{}): {}",
                        purpose, maskEmail(recipient), attempt, SEND_ATTEMPTS, exception.getMessage());
                if (attempt < SEND_ATTEMPTS) {
                    sleepBeforeRetry();
                }
            }
        }
        log.error("Giving up on {} email to {}. The user can request a new link.", purpose, maskEmail(recipient));
    }

    private void sleepBeforeRetry() {
        try {
            Thread.sleep(RETRY_DELAY_MS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    public String unsubscribeUrl(String rawToken) {
        return frontendUrl.replaceAll("/+$", "") + "/unsubscribe?token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
    }

    /**
     * Sends an institution application notification with the configured template.
     * Returns true only when the mail server accepted the message.
     */
    public boolean sendApplicationNotificationEmail(String recipient, String subject,
                                                    String templateName, java.util.Map<String, String> values) {
        if (recipient == null || recipient.isBlank()) {
            log.warn("Cannot send application notification: no recipient address.");
            return false;
        }
        if (!emailConfigured) {
            log.warn("Email is not configured. Application notification ({}) was not sent to: {}",
                    templateName, maskEmail(recipient));
            return false;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("Mail sender is unavailable. Application notification was not sent to {}.", maskEmail(recipient));
            return false;
        }
        java.util.Map<String, String> htmlValues = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, String> entry : values.entrySet()) {
            htmlValues.put(entry.getKey(), escapeHtml(entry.getValue()));
        }
        String html = renderTemplate(templateName, "html", htmlValues);
        String text = renderTemplate(templateName, "txt", values);
        for (int attempt = 1; attempt <= SEND_ATTEMPTS; attempt++) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
                helper.setFrom(new InternetAddress(fromAddress, fromName));
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(text, html);
                mailSender.send(mimeMessage);
                log.info("Application notification email ({}) sent to: {}", templateName, maskEmail(recipient));
                return true;
            } catch (MailException | jakarta.mail.MessagingException | java.io.UnsupportedEncodingException exception) {
                log.error("Failed to send application notification ({}) to {} (attempt {}/{}): {}",
                        templateName, maskEmail(recipient), attempt, SEND_ATTEMPTS, exception.getMessage());
                if (attempt < SEND_ATTEMPTS) {
                    sleepBeforeRetry();
                }
            }
        }
        return false;
    }

    private String renderTemplate(String name, String extension, java.util.Map<String, String> values) {
        String path = "email/" + name + "." + extension;
        try {
            ClassPathResource resource = new ClassPathResource(path);
            String template = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            for (java.util.Map.Entry<String, String> entry : values.entrySet()) {
                template = template.replace("{{" + entry.getKey() + "}}", entry.getValue());
            }
            return template;
        } catch (IOException exception) {
            log.error("Email template {} could not be loaded: {}", path, exception.getMessage());
            return values.getOrDefault("actionUrl", "");
        }
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) return value;
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "unknown";
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) return "***@" + email.substring(atIndex + 1);
        return email.charAt(0) + "***@" + email.substring(atIndex + 1);
    }
}
