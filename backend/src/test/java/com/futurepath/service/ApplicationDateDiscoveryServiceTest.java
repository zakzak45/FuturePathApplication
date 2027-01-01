package com.futurepath.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationDateDiscoveryServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 1);

    @Test
    void extractsExplicitOpeningAndClosingDatesOnly() {
        String html = """
                <html><body>
                <p>Applications for the 2027 academic year open on 1 April 2027 and close on 30 September 2027.</p>
                <p>Some other event happens on 15 August 2027.</p>
                </body></html>
                """;
        ApplicationDateDiscoveryService.DiscoveredDates dates =
                ApplicationDateDiscoveryService.parseApplicationDates(html, TODAY);

        assertTrue(dates.reliable());
        assertEquals(LocalDate.of(2027, 4, 1), dates.openingDate());
        assertEquals(LocalDate.of(2027, 9, 30), dates.closingDate());
        assertEquals(2027, dates.academicYear());
    }

    @Test
    void treatsUnlabelledOrConflictingDatesAsUnreliable() {
        String noClosing = "<html><body><p>Welcome to our open day on 15 August 2027.</p></body></html>";
        assertFalse(ApplicationDateDiscoveryService.parseApplicationDates(noClosing, TODAY).reliable());

        String conflicting = """
                <html><body>
                <p>Applications close on 30 September 2027.</p>
                <p>Applications close on 31 October 2027.</p>
                </body></html>
                """;
        assertFalse(ApplicationDateDiscoveryService.parseApplicationDates(conflicting, TODAY).reliable());
    }

    @Test
    void matchesCalendarYearDatesToTheExplicitAcademicCycle() {
        String html = """
                <html><body>
                <p>Applications for the 2027 academic year open on 1 April 2026 and close on 30 September 2026.</p>
                </body></html>
                """;

        ApplicationDateDiscoveryService.DiscoveredDates matching =
                ApplicationDateDiscoveryService.parseApplicationDates(html, TODAY, 2027);
        ApplicationDateDiscoveryService.DiscoveredDates otherYear =
                ApplicationDateDiscoveryService.parseApplicationDates(html, TODAY, 2028);

        assertTrue(matching.reliable());
        assertEquals(2027, matching.academicYear());
        assertEquals(LocalDate.of(2026, 4, 1), matching.openingDate());
        assertEquals(LocalDate.of(2026, 9, 30), matching.closingDate());
        assertFalse(otherYear.reliable());
    }

    @Test
    void yearSpecificDiscoveryRequiresAnExplicitAcademicYear() {
        String html = """
                <html><body>
                <p>Applications open on 1 April 2026 and close on 30 September 2026.</p>
                </body></html>
                """;

        assertFalse(ApplicationDateDiscoveryService.parseApplicationDates(html, TODAY, 2027).reliable());
    }

    @Test
    void robotsRulesRespectDisallowAndAllowPrefixes() {
        String robots = """
                User-agent: *
                Disallow: /private/
                Allow: /private/public/
                """;
        ApplicationDateDiscoveryService.RobotsRules rules = ApplicationDateDiscoveryService.RobotsRules.parse(robots);
        assertFalse(rules.allows("/private/page"));
        assertTrue(rules.allows("/private/public/page"));
        assertTrue(rules.allows("/admissions"));
    }
}
