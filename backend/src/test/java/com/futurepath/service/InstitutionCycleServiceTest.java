package com.futurepath.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.repository.InstitutionApplicationCycleHistoryRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class InstitutionCycleServiceTest {

    private InstitutionCycleService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2027-01-02T10:00:00Z"), ZoneId.of("Africa/Johannesburg"));
        service = new InstitutionCycleService(
                mock(InstitutionApplicationCycleRepository.class),
                mock(InstitutionApplicationCycleHistoryRepository.class),
                mock(InstitutionRepository.class),
                new ObjectMapper(),
                clock);
    }

    @Test
    void calculatesUpcomingOpeningSoonOpenAndClosedOnTheirBoundaryDays() {
        LocalDate today = LocalDate.of(2027, 1, 2);

        assertEquals("UPCOMING", service.calculateStatus(today.plusDays(15), today.plusDays(25), false, today));
        assertEquals("OPENING_SOON", service.calculateStatus(today.plusDays(14), today.plusDays(20), false, today));
        assertEquals("OPEN", service.calculateStatus(today, today, false, today));
        assertEquals("CLOSED", service.calculateStatus(today.minusDays(2), today.minusDays(1), false, today));
    }

    @Test
    void addsExpectedPrefixWithoutChangingBoundarySemantics() {
        LocalDate today = LocalDate.of(2027, 1, 2);

        assertEquals("EXPECTED_OPENING_SOON",
                service.calculateStatus(today.plusDays(14), today.plusDays(21), true, today));
        assertEquals("EXPECTED_OPEN", service.calculateStatus(today, today.plusDays(1), true, today));
        assertEquals("EXPECTED_CLOSED",
                service.calculateStatus(today.minusDays(1), today.minusDays(1), true, today));
        assertEquals("DATES_NOT_ANNOUNCED", service.calculateStatus(null, null, false, today));
    }

    @Test
    void rejectsAnInvalidDateRangeBeforeAttemptingPersistence() {
        var request = new com.futurepath.dto.InstitutionCycleRequest(
                com.futurepath.entity.InstitutionApplicationCycle.OwnerType.INSTITUTION,
                1L,
                2027,
                2028,
                com.futurepath.entity.InstitutionApplicationCycle.CycleType.MAIN,
                "Main intake",
                LocalDate.of(2027, 5, 2),
                LocalDate.of(2027, 4, 1),
                "https://university.example/apply",
                LocalDate.of(2027, 1, 2),
                "14,7,3");

        assertThrows(IllegalArgumentException.class, () -> service.create(request, 5L));
    }

    @Test
    void expectedProjectionKeepsTheOfficialRecordDatesUnchanged() {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setOwnerType(InstitutionApplicationCycle.OwnerType.INSTITUTION);
        cycle.setApplicationYear(2026);
        cycle.setIntakeYear(2027);
        cycle.setCycleType(InstitutionApplicationCycle.CycleType.MAIN);
        cycle.setCycleName("Main intake");
        cycle.setOpeningDate(LocalDate.of(2026, 4, 1));
        cycle.setClosingDate(LocalDate.of(2026, 10, 31));
        cycle.setReminderDaysBefore("14,7,3");

        var projected = service.toDto(cycle, true);

        assertEquals(LocalDate.of(2026, 4, 1), cycle.getOpeningDate());
        assertEquals(LocalDate.of(2026, 10, 31), cycle.getClosingDate());
        assertEquals(LocalDate.of(2027, 4, 1), projected.displayOpeningDate());
        assertEquals(LocalDate.of(2027, 10, 31), projected.displayClosingDate());
        assertEquals(2027, projected.displayApplicationYear());
    }
}
