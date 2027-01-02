package com.futurepath.dto;

import com.futurepath.entity.Institution;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionDTO {
    
    private Long id;
    private String name;
    private String code;
    private Institution.InstitutionType type;
    private String officialAdmissionsUrl;
    private String province;
    private String city;
    private String websiteUrl;
    private String registrationSourceUrl;
    private boolean registrationVerified;
    private String applicationUrl;
    private String applicationPortalName;
}
