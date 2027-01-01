package com.futurepath.service;

import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Server-side application status rules. All comparisons use Africa/Johannesburg.
 *
 * Rules:
 * - EXPECTED cycles are never OPEN, CLOSING_SOON, OPENING_SOON or UPCOMING, and
 *   never send notifications. They always return EXPECTED.
 * - Missing dates or unverified dates return UNVERIFIED and never look open.
 * - A verified cycle is OPENING_SOON when the opening date is 14 days or fewer away.
 * - A verified cycle is CLOSING_SOON when the official deadline is 14 days or fewer away.
 * - On closing day with no closing time, the cycle stays open until end of day SAST.
 * - With a closing time, the deadline is that exact moment.
 */
public final class ApplicationStatusService {

    public static final String OPEN = "OPEN";
    public static final String CLOSING_SOON = "CLOSING_SOON";
    public static final String OPENING_SOON = "OPENING_SOON";
    public static final String UPCOMING = "UPCOMING";
    public static final String CLOSED = "CLOSED";
    public static final String EXPECTED = "EXPECTED";
    public static final String UNVERIFIED = "UNVERIFIED";

    public static final ZoneId SOUTH_AFRICA = ZoneId.of("Africa/Johannesburg");
    public static final int OPENING_SOON_DAYS = 14;
    public static final int CLOSING_SOON_DAYS = 14;

    private ApplicationStatusService() {
    }

    public static String calculate(InstitutionApplicationCycle cycle, ZonedDateTime now) {
        if (cycle == null) {
            return UNVERIFIED;
        }
        if (cycle.getDateClassification() == DateClassification.EXPECTED) {
            return EXPECTED;
        }
        if (cycle.getVerificationStatus() != VerificationStatus.VERIFIED
                || cycle.getDateClassification() == null) {
            return UNVERIFIED;
        }
        if (cycle.getDateClassification() == DateClassification.HISTORICAL) {
            return CLOSED;
        }
        ZonedDateTime zonedNow = now == null ? ZonedDateTime.now(SOUTH_AFRICA) : now;
        LocalDate opening = cycle.getOpeningDate();
        LocalDate closing = cycle.getClosingDate();
        LocalTime closingTime = cycle.getClosingTime();
        if (closing == null || opening == null) {
            return UNVERIFIED;
        }
        ZonedDateTime deadline = deadline(closing, closingTime, zonedNow.getZone());
        if (!zonedNow.isBefore(deadline)) {
            return CLOSED;
        }
        LocalDate today = zonedNow.toLocalDate();
        if (today.isBefore(opening)) {
            long daysToOpen = ChronoUnit.DAYS.between(today, opening);
            return daysToOpen <= OPENING_SOON_DAYS ? OPENING_SOON : UPCOMING;
        }
        long daysLeft = ChronoUnit.DAYS.between(today, closing);
        return daysLeft <= CLOSING_SOON_DAYS ? CLOSING_SOON : OPEN;
    }

    public static ZonedDateTime deadline(LocalDate closing, LocalTime closingTime, ZoneId zone) {
        if (closing == null) {
            return null;
        }
        ZoneId zoneToUse = zone == null ? SOUTH_AFRICA : zone;
        return closingTime != null
                ? closing.atTime(closingTime).atZone(zoneToUse)
                : closing.plusDays(1).atStartOfDay(zoneToUse);
    }

    public static String label(String status) {
        if (status == null) {
            return "Unverified";
        }
        return switch (status) {
            case OPEN -> "Open";
            case CLOSING_SOON -> "Closing soon";
            case OPENING_SOON -> "Opening soon";
            case UPCOMING -> "Opening later";
            case CLOSED -> "Closed";
            case EXPECTED -> "Expected";
            default -> "Unverified";
        };
    }

    /** Statuses that count as a currently active, verified opportunity. */
    public static boolean isActive(String status) {
        return OPEN.equals(status) || CLOSING_SOON.equals(status);
    }

    /** Statuses that count as a verified future opportunity. */
    public static boolean isUpcoming(String status) {
        return OPENING_SOON.equals(status) || UPCOMING.equals(status);
    }
}
