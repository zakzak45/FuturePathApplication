package com.futurepath.dto;

import com.futurepath.entity.CourseSubjectRequirement;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
public class InstitutionCourseDTO {
    private Long id;
    private Long institutionId;
    private String institutionName;
    private String name;
    private Integer minimumAps;
    private String officialSourceUrl;
    private boolean requirementsVerified;
    private Instant requirementsSourceCheckedAt;
    private List<CourseSubjectRequirement> subjectRequirements;
    private String applicationUrl;
    private LocalDate applicationOpeningDate;
    private LocalDate applicationClosingDate;
    private LocalTime applicationClosingTime;
}
