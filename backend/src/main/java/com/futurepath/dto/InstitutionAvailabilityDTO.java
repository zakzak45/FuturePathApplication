package com.futurepath.dto;

import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
public class InstitutionAvailabilityDTO {

    private Long id;
    private String name;
    private String code;
    private String type;
    private String academicYear;
    private String applicationUrl;
    private LocalDate applicationOpeningDate;
    private LocalDate applicationClosingDate;
    private LocalTime applicationClosingTime;
    private String status;
    /** Exact cycle status: OPEN, CLOSING_SOON, OPENING_SOON, UPCOMING, EXPECTED, UNVERIFIED or CLOSED. */
    private String opportunityStatus;
    private String opportunityStatusLabel;
    private String dateClassification;
    private String intake;
    private Long cycleId;
    private String province;
    private Instant lastUpdated;
    private boolean applicationDatesVerified;
    private String applicationDatesSourceUrl;
    private Instant applicationDatesVerifiedAt;
    private List<CourseAvailabilityDTO> courses;

    @Data
    public static class CourseAvailabilityDTO {
        private Long id;
        private String name;
        private Integer minimumAps;
        private boolean requirementsVerified;
        private Boolean eligible;
        private String applicationUrl;
        private LocalDate applicationOpeningDate;
        private LocalDate applicationClosingDate;
        private LocalTime applicationClosingTime;
        private String status;
        private boolean applicationDatesVerified;
        private List<SubjectRequirementDTO> subjectRequirements;
    }

    @Data
    public static class SubjectRequirementDTO {
        private String subjectName;
        private Integer minimumMark;

        public SubjectRequirementDTO(String subjectName, Integer minimumMark) {
            this.subjectName = subjectName;
            this.minimumMark = minimumMark;
        }
    }
}
