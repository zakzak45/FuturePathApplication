package com.futurepath.dto;

import java.util.List;

public record NsfasDirectoryDTO(
        String officialWebsiteUrl,
        String applicationPortalUrl,
        String informationMessage,
        List<InstitutionCycleDTO> cycles,
        Integer unannouncedIntakeYear
) {}
