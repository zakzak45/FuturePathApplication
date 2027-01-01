package com.futurepath.dto;

import lombok.Data;

import java.time.Instant;

@Data
public class InstitutionFollowDTO {
    private Long id;
    private Long institutionId;
    private String institutionName;
    private String institutionType;
    private String province;
    private String applicationUrl;
    private boolean schoolOpenNotifications;
    private boolean closingReminders;
    private Instant consentAt;
    private Instant unsubscribedAt;
    private Instant createdAt;
}
