package com.futurepath.service;

import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.List;

/**
 * Test double for EmailService that records mail instead of sending it.
 */
class FakeEmailService extends EmailService {

    final List<String> sentTokens = new ArrayList<>();
    final List<String> sentKinds = new ArrayList<>();
    final List<String> recipients = new ArrayList<>();

    FakeEmailService(Environment environment) {
        super(null, "", "no-reply@futurepath.test", "FuturePath", "https://futurepath.test", environment);
    }

    @Override
    public String verificationUrl(String rawToken) {
        return "https://futurepath.test/verify-email?token=" + rawToken;
    }

    @Override
    public String verificationPageUrl() {
        return "https://futurepath.test/verify-email";
    }

    @Override
    public void sendVerificationEmail(String recipient, String displayName, String verificationUrl) {
        record("verification", recipient, verificationUrl);
    }

    @Override
    public void sendVerificationResentEmail(String recipient, String displayName, String verificationUrl) {
        record("resend", recipient, verificationUrl);
    }

    @Override
    public void sendVerificationExpiredEmail(String recipient, String displayName, String resumeUrl) {
        sentKinds.add("expired");
        recipients.add(recipient);
    }

    private void record(String kind, String recipient, String url) {
        sentKinds.add(kind);
        recipients.add(recipient);
        sentTokens.add(url.substring(url.indexOf("token=") + 6));
    }
}
