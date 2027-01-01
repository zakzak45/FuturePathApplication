package com.futurepath.service;

import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApplicationStatusServiceTest {

    private static final ZoneId SA = ZoneId.of("Africa/Johannesburg");

    private InstitutionApplicationCycle cycle(LocalDate opening, LocalDate closing, LocalTime time,
                                              DateClassification classification, VerificationStatus verification) {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setOpeningDate(opening);
        cycle.setClosingDate(closing);
        cycle.setClosingTime(time);
        cycle.setDateClassification(classification);
        cycle.setVerificationStatus(verification);
        return cycle;
    }

    private ZonedDateTime at(int year, int month, int day, int hour, int minute) {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, SA);
    }

    @Test
    void verifiedCycleIsOpenBeforeDeadlineAndClosedAfter() {
        InstitutionApplicationCycle c = cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31),
                null, DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        assertEquals(ApplicationStatusService.OPEN, ApplicationStatusService.calculate(c, at(2026, 6, 1, 10, 0)));
        // Date-only closing stays open until end of closing day SAST.
        assertEquals(ApplicationStatusService.CLOSING_SOON,
                ApplicationStatusService.calculate(c, at(2026, 10, 31, 23, 59)));
        assertEquals(ApplicationStatusService.CLOSED, ApplicationStatusService.calculate(c, at(2026, 11, 1, 0, 0)));
    }

    @Test
    void closingTimeIsRespected() {
        InstitutionApplicationCycle c = cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31),
                LocalTime.of(12, 0), DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        assertEquals(ApplicationStatusService.CLOSING_SOON,
                ApplicationStatusService.calculate(c, at(2026, 10, 31, 11, 59)));
        assertEquals(ApplicationStatusService.CLOSED,
                ApplicationStatusService.calculate(c, at(2026, 10, 31, 12, 0)));
    }

    @Test
    void openingSoonUsesFourteenDayThreshold() {
        InstitutionApplicationCycle c = cycle(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 10, 31),
                null, DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        assertEquals(ApplicationStatusService.UPCOMING,
                ApplicationStatusService.calculate(c, at(2027, 3, 17, 9, 0)));
        assertEquals(ApplicationStatusService.OPENING_SOON,
                ApplicationStatusService.calculate(c, at(2027, 3, 18, 9, 0)));
        assertEquals(ApplicationStatusService.OPEN,
                ApplicationStatusService.calculate(c, at(2027, 4, 1, 0, 0)));
    }

    @Test
    void expectedCycleIsNeverOpenOrOpeningSoon() {
        InstitutionApplicationCycle c = cycle(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 10, 31),
                null, DateClassification.EXPECTED, VerificationStatus.UNVERIFIED);
        assertEquals(ApplicationStatusService.EXPECTED, ApplicationStatusService.calculate(c, at(2026, 5, 1, 0, 0)));
        // Even if the expected window looks open right now, it stays EXPECTED.
        assertEquals(ApplicationStatusService.EXPECTED, ApplicationStatusService.calculate(c, at(2027, 5, 1, 0, 0)));
    }

    @Test
    void unverifiedMissingDatesAndHistoricalAreHandledSafely() {
        assertEquals(ApplicationStatusService.UNVERIFIED, ApplicationStatusService.calculate(
                cycle(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 10, 31), null,
                        DateClassification.VERIFIED, VerificationStatus.UNVERIFIED), at(2027, 5, 1, 0, 0)));
        assertEquals(ApplicationStatusService.UNVERIFIED, ApplicationStatusService.calculate(
                cycle(null, LocalDate.of(2027, 10, 31), null,
                        DateClassification.VERIFIED, VerificationStatus.VERIFIED), at(2027, 5, 1, 0, 0)));
        assertEquals(ApplicationStatusService.UNVERIFIED, ApplicationStatusService.calculate(
                cycle(LocalDate.of(2027, 4, 1), null, null,
                        DateClassification.VERIFIED, VerificationStatus.VERIFIED), at(2027, 5, 1, 0, 0)));
        assertEquals(ApplicationStatusService.CLOSED, ApplicationStatusService.calculate(
                cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31), null,
                        DateClassification.HISTORICAL, VerificationStatus.VERIFIED), at(2027, 5, 1, 0, 0)));
    }
}
