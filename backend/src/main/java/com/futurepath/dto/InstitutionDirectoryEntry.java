package com.futurepath.dto;

import com.futurepath.entity.Institution;

import java.util.List;

public record InstitutionDirectoryEntry(
        Long id,
        String name,
        String code,
        Institution.InstitutionType type,
        String province,
        String city,
        String websiteUrl,
        String applicationUrl,
        String applicationPortalName,
        String officialAdmissionsUrl,
        List<InstitutionCycleDTO> cycles,
        InstitutionCycleDTO relevantCycle
) {}
