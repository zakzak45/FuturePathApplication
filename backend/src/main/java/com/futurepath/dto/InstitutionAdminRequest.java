package com.futurepath.dto;

import com.futurepath.entity.Institution;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InstitutionAdminRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 20) String code,
        @NotNull Institution.InstitutionType type,
        @Size(max = 1000) String websiteUrl,
        @Size(max = 1000) String applicationUrl,
        @Size(max = 120) String applicationPortalName,
        @Size(max = 1000) String officialAdmissionsUrl,
        @Size(max = 40) String province,
        @Size(max = 200) String city
) {}
