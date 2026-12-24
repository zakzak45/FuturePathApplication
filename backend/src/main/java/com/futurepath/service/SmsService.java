package com.futurepath.service;

import com.futurepath.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
@Slf4j
public class SmsService {

    private final String provider;
    private final String twilioAccountSid;
    private final String twilioAuthToken;
    private final String twilioFromNumber;
    private final Environment environment;

    public SmsService(
            @Value("${sms.provider:}") String provider,
            @Value("${sms.twilio.account-sid:}") String twilioAccountSid,
            @Value("${sms.twilio.auth-token:}") String twilioAuthToken,
            @Value("${sms.twilio.from-number:}") String twilioFromNumber,
            Environment environment) {
        this.provider = provider;
        this.twilioAccountSid = twilioAccountSid;
        this.twilioAuthToken = twilioAuthToken;
        this.twilioFromNumber = twilioFromNumber;
        this.environment = environment;
    }

    public void sendPasswordResetCode(String to, String code) {
        if (!isConfigured()) {
            if (!isProduction()) {
                log.warn("SMS is not configured (development mode). Password reset code for {}: {}",
                        maskPhone(to), code);
                return;
            }
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SMS_NOT_CONFIGURED",
                    "SMS sending is not configured. Ask the administrator to set SMS_PROVIDER, TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN and TWILIO_FROM_NUMBER.");
        }

        String recipient = toTwilioNumber(to);
        String body = "Your FuturePath password reset code is " + code
                + ". It expires in 10 minutes. Do not share this code.";
        try {
            postTwilioMessage(recipient, body);
            log.info("Password reset SMS sent to {}", maskPhone(to));
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            log.error("Failed to send password reset SMS to {}: {}", maskPhone(to), exception.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "SMS_SEND_FAILED",
                    "We could not send the SMS code. Check the cellphone number and try again later.");
        }
    }

    public void sendSms(String to, String message) {
        if (to == null || to.isBlank() || message == null || message.isBlank()) {
            return;
        }
        
        // Check if SMS provider is configured
        if (provider == null || provider.isBlank()) {
            log.warn("SMS provider is not configured. Skipping SMS for {}", to);
            return;
        }
        
        // Only send if provider is 'twilio'
        if (!"twilio".equalsIgnoreCase(provider)) {
            log.warn("SMS provider '{}' is not supported. Only 'twilio' is supported.", provider);
            return;
        }
        
        if (twilioAccountSid == null || twilioAccountSid.isBlank()
                || twilioAuthToken == null || twilioAuthToken.isBlank()
                || twilioFromNumber == null || twilioFromNumber.isBlank()) {
            log.warn("Twilio credentials are not configured. SMS for {}: {}", to, message);
            return;
        }

        try {
            postTwilioMessage(toTwilioNumber(to), message);
        } catch (Exception exception) {
            log.error("Failed to send SMS to {}: {}", maskPhone(to), exception.getMessage());
        }
    }

    private boolean isConfigured() {
        return provider != null && !provider.isBlank()
                && "twilio".equalsIgnoreCase(provider)
                && twilioAccountSid != null && !twilioAccountSid.isBlank()
                && twilioAuthToken != null && !twilioAuthToken.isBlank()
                && twilioFromNumber != null && !twilioFromNumber.isBlank();
    }

    private boolean isProduction() {
        return environment != null && environment.acceptsProfiles(Profiles.of("prod", "production"));
    }

    private void postTwilioMessage(String to, String body) throws Exception {
        if (to == null || to.isBlank() || body == null || body.isBlank()) {
            throw new IllegalArgumentException("SMS recipient and message are required.");
        }
        HttpClient client = HttpClient.newHttpClient();
        String form = "To=" + URLEncoder.encode(to, StandardCharsets.UTF_8)
                + "&From=" + URLEncoder.encode(toTwilioNumber(twilioFromNumber), StandardCharsets.UTF_8)
                + "&Body=" + URLEncoder.encode(body, StandardCharsets.UTF_8);
        String credentials = Base64.getEncoder().encodeToString((twilioAccountSid + ":" + twilioAuthToken).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + "/Messages.json"))
                .header("Authorization", "Basic " + credentials)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            log.error("SMS send failed ({}): {}", response.statusCode(), response.body());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "SMS_SEND_FAILED",
                    "We could not send the SMS code. Check the cellphone number and try again later.");
        }
    }

    private String toTwilioNumber(String phone) {
        if (phone == null) {
            return null;
        }
        String cleaned = phone.replaceAll("[\\s\\-().]", "");
        if (cleaned.startsWith("+")) {
            return cleaned;
        }
        if (cleaned.startsWith("27")) {
            return "+" + cleaned;
        }
        if (cleaned.startsWith("0")) {
            return "+27" + cleaned.substring(1);
        }
        return cleaned;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() <= 4) {
            return phone;
        }
        return "***" + phone.substring(phone.length() - 4);
    }
}