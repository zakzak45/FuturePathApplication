package com.futurepath.dto;

import java.util.List;

public record InstitutionDirectoryResponse(
        List<InstitutionDirectoryEntry> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        long totalInstitutions,
        long openCount,
        long openingSoonCount,
        long closedCount,
        List<Integer> availableIntakeYears,
        int targetIntakeYear
) {}
