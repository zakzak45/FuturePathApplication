package com.futurepath.dto;

import lombok.Data;

import java.util.List;

@Data
public class InstitutionApplicationsDTO {
    private Long institutionId;
    private String name;
    private String code;
    private String type;
    private String province;
    private String websiteUrl;
    private String officialAdmissionsUrl;
    private String applicationUrl;
    private Integer nextAcademicYear;
    private boolean unannounced;
    private List<ApplicationCycleDTO> cycles;
}
