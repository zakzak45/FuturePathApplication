package com.futurepath.dto;

import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ApplicationOpportunityDTO {
    private Long institutionId;
    private String institutionName;
    private String institutionCode;
    private String institutionType;
    private String province;
    private String websiteUrl;
    private Long cycleId;
    private Integer academicYear;
    private String intake;
    private String programmeName;
    private String faculty;
    private String campus;
    private LocalDate openingDate;
    private LocalDate closingDate;
    private LocalTime closingTime;
    private String status;
    private String statusLabel;
    private String dateClassification;
    private String verificationStatus;
    private String applicationUrl;
    private String sourceUrl;
    private Instant lastUpdated;
}
