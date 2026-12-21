package com.futurepath.service;

import com.futurepath.entity.ApplicationRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final EmailService emailService;
    private final SmsService smsService;

    public void notifyApplicationStatusChanged(ApplicationRequest request) {
        if (request == null || request.getStudent() == null) return;

        String status = request.getStatus() == null ? "updated" : request.getStatus().name().replace('_', ' ');
        String subject = "FuturePath application update: " + status;
        String body = "Hello " + request.getStudent().getFirstName() + ",\n\n"
                + "Your FuturePath application (" + request.getReferenceNumber() + ") is now: " + status + ".\n"
                + (request.getAdminNotes() == null || request.getAdminNotes().isBlank()
                        ? ""
                        : "Message from FuturePath: " + request.getAdminNotes() + "\n")
                + "\nSign in to your FuturePath account to view the details.\n\nFuturePath Applications";

        try {
            emailService.sendApplicationUpdateEmail(request.getStudent().getEmail(), subject, body);
        } catch (Exception exception) {
            log.error("Failed to send status email: {}", exception.getMessage());
        }

        String smsBody = "FuturePath: application " + request.getReferenceNumber() + " is now " + status + ".";
        try {
            smsService.sendSms(request.getStudent().getPhoneNumber(), smsBody);
        } catch (Exception exception) {
            log.error("Failed to send status SMS: {}", exception.getMessage());
        }
    }
}