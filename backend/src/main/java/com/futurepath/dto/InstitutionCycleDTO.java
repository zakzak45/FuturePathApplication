package com.futurepath.dto;

import com.futurepath.entity.InstitutionApplicationCycle;

import java.time.LocalDate;
import java.util.List;

public record InstitutionCycleDTO(
        Long id,
        InstitutionApplicationCycle.OwnerType ownerType,
        Long institutionId,
        String institutionName,
        int applicationYear,
        int intakeYear,
        InstitutionApplicationCycle.CycleType cycleType,
        String cycleName,
        LocalDate openingDate,
        LocalDate closingDate,
        LocalDate lastVerifiedAt,
        String officialSourceUrl,
        boolean expected,
        int displayApplicationYear,
        LocalDate displayOpeningDate,
        LocalDate displayClosingDate,
        String status,
        List<Integer> reminderDaysBefore,
        boolean archived
) {}
