package com.futurepath.dto;

import java.time.LocalDate;

public record AdmissionsCalendarEntryRequest(
        String institutionName,
        LocalDate openingDate,
        LocalDate closingDate,
        String sourceUrl,
        String applicationUrl) {
}
