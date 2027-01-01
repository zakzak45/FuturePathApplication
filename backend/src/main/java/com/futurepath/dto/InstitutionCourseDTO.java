package com.futurepath.dto;

import lombok.Data;

@Data
public class InstitutionCourseDTO {
    private Long id;
    private Long institutionId;
    private String institutionName;
    private String name;
    private String applicationUrl;
}
