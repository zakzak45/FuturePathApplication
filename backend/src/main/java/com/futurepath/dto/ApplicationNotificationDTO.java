package com.futurepath.dto;

import lombok.Data;

import java.time.Instant;

@Data
public class ApplicationNotificationDTO {
    private Long id;
    private Long institutionId;
    private String institutionName;
    private Long cycleId;
    private String eventType;
    private String status;
    private Instant scheduledFor;
    private Instant sentAt;
    private Instant createdAt;
}
