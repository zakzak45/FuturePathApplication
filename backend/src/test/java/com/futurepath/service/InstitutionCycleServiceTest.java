package com.futurepath.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futurepath.dto.InstitutionCycleRequest;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycleHistory;
import com.futurepath.repository.InstitutionApplicationCycleHistoryRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstitutionCycleServiceTest {

    private InstitutionCycleService service;
    private InstitutionApplicationCycleRepository cycleRepository;
    private InstitutionApplicationCycleHistoryRepository historyRepository;
    private InstitutionRepository institutionRepository;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2027-01-02T10:00:00Z"), ZoneId.of("Africa/Johannesburg"));
        cycleRepository = mock(InstitutionApplicationCycleRepository.class);
        historyRepository = mock(InstitutionApplicationCycleHistoryRepository.class);
        institutionRepository = mock(InstitutionRepository.class);
        service = new InstitutionCycleService(
                cycleRepository,
                historyRepository,
                institutionRepository,
                new ObjectMapper().findAndRegisterModules(),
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
    void calculatesStatusWhenOnlyTheOpeningDateHasBeenPublished() {
        LocalDate today = LocalDate.of(2027, 1, 2);
        LocalDate opening = LocalDate.of(2027, 3, 1);

        assertEquals("UPCOMING", service.calculateStatus(opening, null, false, today));
        assertEquals("OPEN", service.calculateStatus(opening, null, false, opening));
        assertEquals("DATES_NOT_ANNOUNCED",
                service.calculateStatus(null, LocalDate.of(2027, 9, 30), false, today));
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
    void acceptsDatedCyclesWithoutVerificationMetadata() {
        Institution institution = new Institution();
        institution.setId(1L);
        institution.setType(Institution.InstitutionType.UNIVERSITY);
        when(institutionRepository.findById(1L)).thenReturn(Optional.of(institution));
        when(cycleRepository.findFirstByOwnerKeyAndApplicationYearAndIntakeYearAndCycleTypeAndCycleNameIgnoreCaseAndArchivedFalse(
                "INSTITUTION:1", 2027, 2028, InstitutionApplicationCycle.CycleType.MAIN, "Main intake"))
                .thenReturn(Optional.empty());
        when(cycleRepository.findByArchivedFalseAndApplicationYear(2027)).thenReturn(List.of());
        when(cycleRepository.save(any(InstitutionApplicationCycle.class))).thenAnswer(invocation -> {
            InstitutionApplicationCycle cycle = invocation.getArgument(0);
            cycle.setId(20L);
            return cycle;
        });

        InstitutionCycleRequest request = new InstitutionCycleRequest(
                InstitutionApplicationCycle.OwnerType.INSTITUTION,
                1L,
                2027,
                2028,
                InstitutionApplicationCycle.CycleType.MAIN,
                "Main intake",
                LocalDate.of(2027, 4, 1),
                null,
                null,
                null,
                "14,7,3");

        var saved = service.create(request, 5L);

        assertEquals(LocalDate.of(2027, 4, 1), saved.openingDate());
        assertEquals(null, saved.closingDate());
        assertEquals(null, saved.officialSourceUrl());
        assertEquals(null, saved.lastVerifiedAt());
    }

    @Test
    void historicalDatesAreNotProjectedIntoAnUnannouncedApplicationYear() {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setOwnerType(InstitutionApplicationCycle.OwnerType.INSTITUTION);
        cycle.setApplicationYear(2026);
        cycle.setIntakeYear(2027);
        cycle.setCycleType(InstitutionApplicationCycle.CycleType.MAIN);
        cycle.setCycleName("Main intake");
        cycle.setOpeningDate(LocalDate.of(2026, 4, 1));
        cycle.setClosingDate(LocalDate.of(2026, 10, 31));
        cycle.setReminderDaysBefore("14,7,3");

        var dto = service.toDto(cycle);

        assertEquals(LocalDate.of(2026, 4, 1), cycle.getOpeningDate());
        assertEquals(LocalDate.of(2026, 10, 31), cycle.getClosingDate());
        assertEquals(LocalDate.of(2026, 4, 1), dto.displayOpeningDate());
        assertEquals(LocalDate.of(2026, 10, 31), dto.displayClosingDate());
        assertEquals(2026, dto.displayApplicationYear());
        assertFalse(dto.expected());
    }

    @Test
    void reportsTheNextNsfasIntakeAsUnannouncedWhenNoOfficialCycleExists() {
        when(cycleRepository.findByArchivedFalseAndOwnerTypeOrderByOpeningDateAsc(
                InstitutionApplicationCycle.OwnerType.NSFAS)).thenReturn(List.of());

        var directory = service.getNsfasDirectory();

        assertEquals(2028, directory.unannouncedIntakeYear());
        assertEquals("https://my.nsfas.org.za/", directory.applicationPortalUrl());
    }
}
