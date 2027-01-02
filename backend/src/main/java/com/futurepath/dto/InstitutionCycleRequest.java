package com.futurepath.dto;

import com.futurepath.entity.InstitutionApplicationCycle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record InstitutionCycleRequest(
        InstitutionApplicationCycle.OwnerType ownerType,
        Long institutionId,
        @NotNull Integer applicationYear,
        @NotNull Integer intakeYear,
        @NotNull InstitutionApplicationCycle.CycleType cycleType,
        @NotBlank @Size(max = 120) String cycleName,
        LocalDate openingDate,
        LocalDate closingDate,
        @Size(max = 1000) String officialSourceUrl,
        LocalDate lastVerifiedAt,
        @Size(max = 40) String reminderDaysBefore
) {}
