package com.futurepath.dto;

import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ApplicationCycleDTO {
    private Long id;
    private Long institutionId;
    private String institutionName;
    private String institutionCode;
    private String institutionType;
    private String province;
    private Integer academicYear;
    private String intake;
    private Long programmeId;
    private String programmeName;
    private String faculty;
    private String campus;
    private LocalDate openingDate;
    private LocalDate closingDate;
    private LocalTime closingTime;
    private String timezone;
    private String sourceUrl;
    private String applicationUrl;
    private String dateClassification;
    private String verificationStatus;
    private LocalDate sourcePublishedAt;
    private Instant lastCheckedAt;
    private Instant lastUpdatedAt;
    private String status;
    private String statusLabel;
    /** CURRENT, UPCOMING_VERIFIED, EXPECTED, UNANNOUNCED or HISTORICAL. */
    private String group;
}
