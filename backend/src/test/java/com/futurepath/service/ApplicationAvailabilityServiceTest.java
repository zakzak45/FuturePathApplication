package com.futurepath.service;

import com.futurepath.config.TimeConfig;
import com.futurepath.entity.ApsMarkBand;
import com.futurepath.entity.CourseSubjectRequirement;
import com.futurepath.entity.Institution;
import com.futurepath.entity.StudentSubjectMark;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ApplicationAvailabilityServiceTest {

    private static final ZonedDateTime MORNING_OF_CLOSING_DAY =
            ZonedDateTime.of(2026, 9, 30, 8, 0, 0, 0, TimeConfig.SOUTH_AFRICA_ZONE);

    @Test
    void dateOnlyDeadlineStaysOpenAsDueTodayUntilEndOfDay() {
        String earlyMorning = ApplicationAvailabilityService.calculateStatus(
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 9, 30), null, MORNING_OF_CLOSING_DAY);
        String lastMinute = ApplicationAvailabilityService.calculateStatus(
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 9, 30), null,
                ZonedDateTime.of(2026, 9, 30, 23, 59, 0, 0, TimeConfig.SOUTH_AFRICA_ZONE));

        assertEquals(ApplicationAvailabilityService.STATUS_DUE_TODAY, earlyMorning);
        assertEquals(ApplicationAvailabilityService.STATUS_DUE_TODAY, lastMinute);
    }

    @Test
    void suppliedClosingTimeIsRespected() {
        ZonedDateTime nineAm = ZonedDateTime.of(2026, 9, 30, 9, 0, 0, 0, TimeConfig.SOUTH_AFRICA_ZONE);
        assertEquals(ApplicationAvailabilityService.STATUS_DUE_TODAY,
                ApplicationAvailabilityService.calculateStatus(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2026, 9, 30), LocalTime.of(12, 0), nineAm));
        assertEquals(ApplicationAvailabilityService.STATUS_CLOSED,
                ApplicationAvailabilityService.calculateStatus(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2026, 9, 30), LocalTime.of(8, 30), nineAm));
    }

    @Test
    void closedUpcomingOpenAndUnverifiedDatesAreHandledSafely() {
        ZonedDateTime now = ZonedDateTime.of(2026, 12, 30, 10, 0, 0, 0, TimeConfig.SOUTH_AFRICA_ZONE);
        assertEquals(ApplicationAvailabilityService.STATUS_CLOSED,
                ApplicationAvailabilityService.calculateStatus(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2026, 9, 30), null, now));
        assertEquals(ApplicationAvailabilityService.STATUS_UPCOMING,
                ApplicationAvailabilityService.calculateStatus(
                        LocalDate.of(2027, 4, 1), LocalDate.of(2027, 9, 30), null, now));
        assertEquals(ApplicationAvailabilityService.STATUS_OPEN,
                ApplicationAvailabilityService.calculateStatus(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2027, 9, 30), null, now));
        assertEquals(ApplicationAvailabilityService.STATUS_UNVERIFIED,
                ApplicationAvailabilityService.calculateStatus(null, null, null, now));
        assertEquals(ApplicationAvailabilityService.STATUS_UNVERIFIED,
                ApplicationAvailabilityService.calculateStatus(LocalDate.of(2026, 1, 1), null, null, now));
        // A future deadline without a confirmed opening date must never be shown as open.
        assertEquals(ApplicationAvailabilityService.STATUS_UNVERIFIED,
                ApplicationAvailabilityService.calculateStatus(null, LocalDate.of(2027, 9, 30), null, now));
        // Unverified dates are never shown as open, even when the window looks open.
        assertEquals(ApplicationAvailabilityService.STATUS_UNVERIFIED,
                ApplicationAvailabilityService.calculateStatus(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2027, 9, 30), null, false, now));
    }

    @Test
    void calculatesApsFromBestSubjectsExcludingLifeOrientationUnlessConfigured() {
        Institution institution = new Institution();
        institution.setApsRulesVerified(true);
        institution.setApsSubjectsToCount(2);
        institution.setLifeOrientationCounts(false);
        institution.setApsMarkBands(List.of(
                new ApsMarkBand(0, 49, 1),
                new ApsMarkBand(50, 69, 4),
                new ApsMarkBand(70, 100, 7)));
        List<StudentSubjectMark> marks = List.of(
                new StudentSubjectMark("Mathematics", 85, false),
                new StudentSubjectMark("Life Orientation", 95, true),
                new StudentSubjectMark("English", 60, false));

        Integer aps = ApplicationAvailabilityService.calculateAps(institution, marks);

        assertEquals(11, aps);
        assertNull(ApplicationAvailabilityService.calculateAps(institution, List.of()));
    }

    @Test
    void courseSubjectRequirementsAreRepresentedWithoutInventingEligibility() {
        CourseSubjectRequirement requirement = new CourseSubjectRequirement("Mathematics", 60);
        assertEquals("Mathematics", requirement.getSubjectName());
        assertEquals(60, requirement.getMinimumMark());
    }
}
