package com.futurepath.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ApplicationCycleRequest {
    private Integer academicYear;
    private String intake;
    private Long programmeId;
    private String programmeName;
    private String faculty;
    private String campus;
    private LocalDate openingDate;
    private LocalDate closingDate;
    private LocalTime closingTime;
    private String sourceUrl;
    private String applicationUrl;
    private String dateClassification;
    private String verificationStatus;
    private LocalDate sourcePublishedAt;
    private String reason;
}
