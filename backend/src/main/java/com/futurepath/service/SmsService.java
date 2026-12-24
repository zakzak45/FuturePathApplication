package com.futurepath.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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

    public SmsService(
            @Value("${sms.provider:}") String provider,
            @Value("${sms.twilio.account-sid:}") String twilioAccountSid,
            @Value("${sms.twilio.auth-token:}") String twilioAuthToken,
            @Value("${sms.twilio.from-number:}") String twilioFromNumber) {
        this.provider = provider;
        this.twilioAccountSid = twilioAccountSid;
        this.twilioAuthToken = twilioAuthToken;
        this.twilioFromNumber = twilioFromNumber;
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
            HttpClient client = HttpClient.newHttpClient();
            String form = "To=" + URLEncoder.encode(to, StandardCharsets.UTF_8)
                    + "&From=" + URLEncoder.encode(twilioFromNumber, StandardCharsets.UTF_8)
                    + "&Body=" + URLEncoder.encode(message, StandardCharsets.UTF_8);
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
            }
        } catch (Exception exception) {
            log.error("Failed to send SMS to {}: {}", to, exception.getMessage());
        }
    }
}