package com.futurepath.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailHost;
    private final String fromAddress;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:no-reply@futurepath.co.za}") String fromAddress) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.fromAddress = fromAddress;
    }

    public void sendApplicationUpdateEmail(String recipient, String subject, String body) {
        if (recipient == null || recipient.isBlank()) return;
        if (mailHost == null || mailHost.isBlank()) {
            log.warn("Email is not configured. Application update for {}: {}", recipient, body);
            return;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("Mail sender is unavailable. Application update email was not sent to {}.", recipient);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.error("Failed to send application update email to {}: {}", recipient, exception.getMessage());
        }
    }

    public void sendPasswordResetEmail(String recipient, String resetLink) {
        if (mailHost == null || mailHost.isBlank()) {
            log.warn("Email is not configured (spring.mail.host is empty). "
                    + "Password reset link for {}: {}", recipient, resetLink);
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.error("Mail sender is unavailable. Password reset email was not sent to {}.", recipient);
            return;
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
        } catch (MailException exception) {
            log.error("Failed to send password reset email to {}: {}", recipient, exception.getMessage());
        }
    }
}
