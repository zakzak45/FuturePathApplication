package com.futurepath.dto;

import lombok.Data;

@Data
public class FollowRequestDTO {
    private Long institutionId;
    private Boolean schoolOpenNotifications;
    private Boolean closingReminders;
    private Boolean consent;
}
