package com.futurepath.service;

import com.futurepath.dto.InstitutionAvailabilityDTO;
import com.futurepath.entity.ApsMarkBand;
import com.futurepath.entity.CourseSubjectRequirement;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.StudentSubjectMark;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Authoritative application availability and ranking logic. All date comparisons
 * use Africa/Johannesburg time. Reads application cycles when present and falls
 * back to the legacy flat institution/course dates otherwise.
 *
 * Legacy status rules:
 * - OPEN: the application period has started and the verified closing deadline has not passed.
 * - DUE_TODAY: a refinement of OPEN where the verified deadline is later today.
 * - UPCOMING: the verified opening date is in the future.
 * - CLOSED: the verified closing date has passed.
 * - UNVERIFIED: reliable dates or a verified state cannot be established. Never shown as open.
 *
 * Cycle status rules live in {@link ApplicationStatusService}.
 */
@Service
public class ApplicationAvailabilityService {

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_DUE_TODAY = "DUE_TODAY";
    public static final String STATUS_UPCOMING = "UPCOMING";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String STATUS_UNVERIFIED = "UNVERIFIED";

    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository courseRepository;
    private final ApplicationRequestRepository requestRepository;
    private final InstitutionApplicationCycleRepository cycleRepository;
    private final Clock clock;

    public ApplicationAvailabilityService(
            InstitutionRepository institutionRepository,
            InstitutionCourseRepository courseRepository,
            ApplicationRequestRepository requestRepository,
            InstitutionApplicationCycleRepository cycleRepository,
            Clock clock) {
        this.institutionRepository = institutionRepository;
        this.courseRepository = courseRepository;
        this.requestRepository = requestRepository;
        this.cycleRepository = cycleRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<InstitutionAvailabilityDTO> getAvailable(Long studentId) {
        return rankedUniVersities(studentId, true);
    }

    @Transactional(readOnly = true)
    public List<InstitutionAvailabilityDTO> getUpcoming(Long studentId) {
        return rankedUniVersities(studentId, false);
    }

    private List<InstitutionAvailabilityDTO> rankedUniVersities(Long studentId, boolean available) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<StudentSubjectMark> marks = studentId == null ? null : latestSubjectMarks(studentId);
        List<Institution> universities = institutionRepository.findAll();
        List<Long> institutionIds = universities.stream().map(Institution::getId).toList();
        Map<Long, List<InstitutionApplicationCycle>> cyclesByInstitution = cycleRepository
                .findByInstitutionIdIn(institutionIds).stream()
                .collect(Collectors.groupingBy(cycle -> cycle.getInstitution().getId()));
        List<InstitutionAvailabilityDTO> results = new ArrayList<>();

        for (Institution institution : universities) {
            List<InstitutionApplicationCycle> cycles =
                    cyclesByInstitution.getOrDefault(institution.getId(), List.of());
            List<Window> windows = cycles.isEmpty()
                    ? legacyWindows(institution, now)
                    : cycleWindows(institution, cycles, now);

            Window chosen = chooseWindow(windows, available, institution);
            if (chosen == null) {
                continue;
            }

            List<InstitutionCourse> courses = courseRepository.findByInstitutionIdOrderByNameAsc(institution.getId());
            Integer aps = marks == null ? null : calculateAps(institution, marks);
            List<InstitutionAvailabilityDTO.CourseAvailabilityDTO> courseDtos = new ArrayList<>();
            boolean hadEligibilityFiltered = false;
            boolean anyCourseWanted = false;
            String preferredStatus = null;

            for (InstitutionCourse course : courses) {
                Window courseWindow = courseWindow(institution, course, cycles, chosen, now);
                String courseStatus = courseWindow.legacyStatus;
                boolean courseWanted = available
                        ? isOpen(courseStatus) && isValidApplicationUrl(courseWindow.applicationUrl)
                        : STATUS_UPCOMING.equals(courseStatus);
                if (!courseWanted) {
                    continue;
                }
                anyCourseWanted = true;
                if (preferredStatus == null) {
                    preferredStatus = courseStatus;
                }

                Boolean eligible = evaluateEligibility(course, aps, marks);
                if (Boolean.FALSE.equals(eligible)) {
                    hadEligibilityFiltered = true;
                    continue;
                }
                InstitutionAvailabilityDTO.CourseAvailabilityDTO courseDto =
                        new InstitutionAvailabilityDTO.CourseAvailabilityDTO();
                courseDto.setId(course.getId());
                courseDto.setName(course.getName());
                courseDto.setMinimumAps(course.getMinimumAps());
                courseDto.setRequirementsVerified(course.isRequirementsVerified());
                courseDto.setEligible(eligible);
                courseDto.setApplicationUrl(courseWindow.applicationUrl);
                courseDto.setApplicationOpeningDate(courseWindow.openingDate);
                courseDto.setApplicationClosingDate(courseWindow.closingDate);
                courseDto.setApplicationClosingTime(courseWindow.closingTime);
                courseDto.setStatus(courseStatus);
                courseDto.setApplicationDatesVerified(courseWindow.verified);
                courseDto.setSubjectRequirements(course.getSubjectRequirements().stream()
                        .map(requirement -> new InstitutionAvailabilityDTO.SubjectRequirementDTO(
                                requirement.getSubjectName(), requirement.getMinimumMark()))
                        .toList());
                courseDtos.add(courseDto);
            }

            // If verified eligibility filtering removed every course, do not show the institution as an option.
            if (marks != null && hadEligibilityFiltered && courseDtos.isEmpty() && anyCourseWanted) {
                continue;
            }
            // Keep the institution only when it or a programme is genuinely available/upcoming.
            if (chosen == null && !anyCourseWanted) {
                continue;
            }
            if (available && courseDtos.isEmpty() && !(chosen != null && courses.isEmpty())) {
                continue;
            }
            if (!available && courseDtos.isEmpty() && chosen == null) {
                continue;
            }

            InstitutionAvailabilityDTO dto = toAvailability(institution, chosen, now);
            dto.setCourses(courseDtos);
            results.add(dto);
        }

        results.sort(Comparator
                .comparingInt((InstitutionAvailabilityDTO item) ->
                        STATUS_DUE_TODAY.equals(item.getStatus()) ? 0 : 1)
                .thenComparing(item -> item.getApplicationClosingDate(),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(InstitutionAvailabilityDTO::getName, String.CASE_INSENSITIVE_ORDER));
        return results;
    }

    private List<Window> legacyWindows(Institution institution, ZonedDateTime now) {
        String status = calculateStatus(
                institution.getApplicationOpeningDate(),
                institution.getApplicationClosingDate(),
                institution.getApplicationClosingTime(),
                institution.isApplicationDatesVerified(),
                now);
        Window window = new Window();
        window.openingDate = institution.getApplicationOpeningDate();
        window.closingDate = institution.getApplicationClosingDate();
        window.closingTime = institution.getApplicationClosingTime();
        window.verified = institution.isApplicationDatesVerified();
        window.legacyStatus = status;
        window.opportunityStatus = legacyToOpportunity(status);
        window.classification = institution.isApplicationDatesVerified()
                ? DateClassification.VERIFIED.name() : DateClassification.UNVERIFIED.name();
        window.applicationUrl = resolveApplicationUrl(institution);
        window.sourceUrl = institution.getApplicationDatesSourceUrl();
        window.verifiedAt = institution.getApplicationDatesVerifiedAt();
        window.lastUpdated = institution.getApplicationDatesUpdatedAt();
        window.academicYear = institution.getAcademicYear();
        window.intake = ApplicationCycleService.INTAKE_MAIN;
        window.programmeId = null;
        return List.of(window);
    }

    private List<Window> cycleWindows(Institution institution, List<InstitutionApplicationCycle> cycles,
                                      ZonedDateTime now) {
        List<Window> windows = new ArrayList<>();
        for (InstitutionApplicationCycle cycle : cycles) {
            String status = ApplicationStatusService.calculate(cycle, now);
            Window window = new Window();
            window.cycleId = cycle.getId();
            window.programmeId = cycle.getProgrammeId();
            window.openingDate = cycle.getOpeningDate();
            window.closingDate = cycle.getClosingDate();
            window.closingTime = cycle.getClosingTime();
            window.verified = cycle.getDateClassification() == DateClassification.VERIFIED
                    && cycle.getVerificationStatus() == VerificationStatus.VERIFIED;
            window.opportunityStatus = status;
            window.legacyStatus = opportunityToLegacy(status);
            window.classification = cycle.getDateClassification() == null
                    ? null : cycle.getDateClassification().name();
            String url = cycle.getApplicationUrl();
            window.applicationUrl = isValidApplicationUrl(url) ? url : resolveApplicationUrl(institution);
            window.sourceUrl = cycle.getSourceUrl() != null
                    ? cycle.getSourceUrl() : institution.getApplicationDatesSourceUrl();
            window.verifiedAt = cycle.getLastCheckedAt();
            window.lastUpdated = cycle.getLastUpdatedAt();
            window.academicYear = cycle.getAcademicYear();
            window.intake = cycle.getIntake();
            windows.add(window);
        }
        return windows;
    }

    private Window chooseWindow(List<Window> windows, boolean available, Institution institution) {
        List<Window> matching = windows.stream()
                .filter(window -> available
                        ? (isOpen(window.legacyStatus) && isValidApplicationUrl(window.applicationUrl))
                        : STATUS_UPCOMING.equals(window.legacyStatus))
                .toList();
        if (matching.isEmpty()) {
            return null;
        }
        if (available) {
            return matching.stream()
                    .min(Comparator
                            .comparingInt((Window window) -> STATUS_DUE_TODAY.equals(window.legacyStatus) ? 0 : 1)
                            .thenComparing(window -> window.closingDate,
                                    Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(window -> window.openingDate,
                                    Comparator.nullsLast(Comparator.naturalOrder())))
                    .orElse(matching.get(0));
        }
        return matching.stream()
                .min(Comparator
                        .comparingInt((Window window) ->
                                ApplicationStatusService.OPENING_SOON.equals(window.opportunityStatus) ? 0 : 1)
                        .thenComparing(window -> window.openingDate,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(matching.get(0));
    }

    private Window courseWindow(Institution institution, InstitutionCourse course,
                                List<InstitutionApplicationCycle> cycles, Window chosen, ZonedDateTime now) {
        // Programme-specific cycle first.
        for (InstitutionApplicationCycle cycle : cycles) {
            if (cycle.getProgrammeId() != null && cycle.getProgrammeId().equals(course.getId())) {
                List<Window> windows = cycleWindows(institution, List.of(cycle), now);
                return windows.get(0);
            }
        }
        boolean hasOwnDates = course.getApplicationOpeningDate() != null
                || course.getApplicationClosingDate() != null;
        if (hasOwnDates) {
            Window window = new Window();
            window.openingDate = course.getApplicationOpeningDate() != null
                    ? course.getApplicationOpeningDate() : chosen.openingDate;
            window.closingDate = course.getApplicationClosingDate() != null
                    ? course.getApplicationClosingDate() : chosen.closingDate;
            window.closingTime = course.getApplicationClosingDate() != null
                    ? course.getApplicationClosingTime() : chosen.closingTime;
            boolean verified = course.isApplicationDatesVerified() && chosen.verified;
            String status = calculateStatus(window.openingDate, window.closingDate, window.closingTime,
                    verified, now);
            window.verified = verified;
            window.legacyStatus = status;
            window.opportunityStatus = legacyToOpportunity(status);
            window.applicationUrl = course.getApplicationUrl() != null
                    && !course.getApplicationUrl().isBlank()
                    ? course.getApplicationUrl() : chosen.applicationUrl;
            window.classification = verified ? DateClassification.VERIFIED.name() : DateClassification.UNVERIFIED.name();
            window.academicYear = chosen.academicYear;
            window.intake = chosen.intake;
            window.programmeId = course.getId();
            return window;
        }
        // Inherit the chosen institution/cycle window.
        Window inherited = new Window();
        inherited.openingDate = chosen.openingDate;
        inherited.closingDate = chosen.closingDate;
        inherited.closingTime = chosen.closingTime;
        inherited.verified = chosen.verified;
        inherited.legacyStatus = chosen.legacyStatus;
        inherited.opportunityStatus = chosen.opportunityStatus;
        inherited.classification = chosen.classification;
        inherited.applicationUrl = chosen.applicationUrl;
        inherited.academicYear = chosen.academicYear;
        inherited.intake = chosen.intake;
        inherited.programmeId = course.getId();
        return inherited;
    }

    private static boolean isOpen(String status) {
        return STATUS_OPEN.equals(status) || STATUS_DUE_TODAY.equals(status);
    }

    static String legacyToOpportunity(String legacyStatus) {
        if (STATUS_DUE_TODAY.equals(legacyStatus)) {
            return ApplicationStatusService.CLOSING_SOON;
        }
        if (STATUS_OPEN.equals(legacyStatus)) {
            return ApplicationStatusService.OPEN;
        }
        if (STATUS_UPCOMING.equals(legacyStatus)) {
            return ApplicationStatusService.OPENING_SOON;
        }
        if (STATUS_CLOSED.equals(legacyStatus)) {
            return ApplicationStatusService.CLOSED;
        }
        return ApplicationStatusService.UNVERIFIED;
    }

    static String opportunityToLegacy(String opportunityStatus) {
        if (ApplicationStatusService.OPEN.equals(opportunityStatus)) {
            return STATUS_OPEN;
        }
        if (ApplicationStatusService.CLOSING_SOON.equals(opportunityStatus)) {
            return STATUS_OPEN;
        }
        if (ApplicationStatusService.OPENING_SOON.equals(opportunityStatus)
                || ApplicationStatusService.UPCOMING.equals(opportunityStatus)) {
            return STATUS_UPCOMING;
        }
        if (ApplicationStatusService.CLOSED.equals(opportunityStatus)) {
            return STATUS_CLOSED;
        }
        return STATUS_UNVERIFIED;
    }

    private static String resolveApplicationUrl(Institution institution) {
        if (institution.getApplicationUrl() != null && !institution.getApplicationUrl().isBlank()) {
            return institution.getApplicationUrl();
        }
        return institution.getOfficialAdmissionsUrl();
    }

    public static boolean isValidApplicationUrl(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme();
            return ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    && uri.getHost() != null && !uri.getHost().isBlank();
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static String calculateStatus(LocalDate opening, LocalDate closing, LocalTime closingTime,
                                         ZonedDateTime now) {
        return calculateStatus(opening, closing, closingTime, true, now);
    }

    /**
     * Calculates the legacy application status. Public so the rules can be unit tested directly.
     */
    public static String calculateStatus(LocalDate opening, LocalDate closing, LocalTime closingTime,
                                         boolean datesVerified, ZonedDateTime now) {
        if (now == null || !datesVerified) {
            return STATUS_UNVERIFIED;
        }
        LocalDate today = now.toLocalDate();
        if (closing == null) {
            return STATUS_UNVERIFIED;
        }
        ZonedDateTime deadline = closingTime != null
                ? closing.atTime(closingTime).atZone(now.getZone())
                : closing.plusDays(1).atStartOfDay(now.getZone());
        if (!now.isBefore(deadline)) {
            return STATUS_CLOSED;
        }
        if (opening != null && today.isBefore(opening)) {
            return STATUS_UPCOMING;
        }
        if (opening == null) {
            // The start of the application period is not confirmed, so never claim it is open.
            return STATUS_UNVERIFIED;
        }
        if (closing.equals(today)) {
            return STATUS_DUE_TODAY;
        }
        return STATUS_OPEN;
    }

    private List<StudentSubjectMark> latestSubjectMarks(Long studentId) {
        return requestRepository.findFirstByStudentIdOrderByCreatedAtDesc(studentId)
                .map(request -> request.getSubjectMarks() == null ? List.<StudentSubjectMark>of()
                        : request.getSubjectMarks())
                .filter(marks -> !marks.isEmpty())
                .orElse(null);
    }

    public static Integer calculateAps(Institution institution, List<StudentSubjectMark> marks) {
        if (institution == null || !institution.isApsRulesVerified() || marks == null || marks.isEmpty()) {
            return null;
        }
        Integer subjectsToCount = institution.getApsSubjectsToCount();
        List<ApsMarkBand> bands = institution.getApsMarkBands();
        if (subjectsToCount == null || subjectsToCount < 1 || bands == null || bands.isEmpty()) {
            return null;
        }
        boolean lifeOrientationCounts = Boolean.TRUE.equals(institution.getLifeOrientationCounts());
        List<Integer> countedMarks = marks.stream()
                .filter(mark -> mark.getMark() != null)
                .filter(mark -> lifeOrientationCounts || !mark.getLifeOrientation())
                .map(StudentSubjectMark::getMark)
                .sorted(Comparator.reverseOrder())
                .limit(subjectsToCount)
                .toList();
        if (countedMarks.isEmpty()) {
            return null;
        }
        int total = 0;
        for (Integer mark : countedMarks) {
            Integer points = pointsFor(mark, bands);
            if (points == null) {
                return null;
            }
            total += points;
        }
        return total;
    }

    private static Integer pointsFor(int mark, List<ApsMarkBand> bands) {
        for (ApsMarkBand band : bands) {
            if (band.getMinimumMark() != null && band.getMaximumMark() != null && band.getPoints() != null
                    && mark >= band.getMinimumMark() && mark <= band.getMaximumMark()) {
                return band.getPoints();
            }
        }
        return null;
    }

    private Boolean evaluateEligibility(InstitutionCourse course, Integer aps, List<StudentSubjectMark> marks) {
        if (marks == null || !course.isRequirementsVerified()) {
            return null;
        }
        if (course.getMinimumAps() != null) {
            if (aps == null || aps < course.getMinimumAps()) {
                return false;
            }
        }
        for (CourseSubjectRequirement requirement : course.getSubjectRequirements()) {
            if (requirement.getSubjectName() == null || requirement.getMinimumMark() == null) {
                continue;
            }
            String wanted = requirement.getSubjectName().trim().toLowerCase(Locale.ROOT);
            Integer best = marks.stream()
                    .filter(mark -> mark.getMark() != null && mark.getSubjectName() != null)
                    .filter(mark -> {
                        String name = mark.getSubjectName().trim().toLowerCase(Locale.ROOT);
                        return name.equals(wanted) || name.contains(wanted) || wanted.contains(name);
                    })
                    .map(StudentSubjectMark::getMark)
                    .max(Integer::compareTo)
                    .orElse(null);
            if (best == null || best < requirement.getMinimumMark()) {
                return false;
            }
        }
        return true;
    }

    private InstitutionAvailabilityDTO toAvailability(Institution institution, Window window, ZonedDateTime now) {
        InstitutionAvailabilityDTO dto = new InstitutionAvailabilityDTO();
        dto.setId(institution.getId());
        dto.setName(institution.getName());
        dto.setCode(institution.getCode());
        dto.setType(institution.getType() == null ? null : institution.getType().name());
        dto.setProvince(institution.getProvince());
        dto.setAcademicYear(window.academicYear == null ? null : String.valueOf(window.academicYear));
        dto.setApplicationUrl(window.applicationUrl);
        dto.setApplicationOpeningDate(window.openingDate);
        dto.setApplicationClosingDate(window.closingDate);
        dto.setApplicationClosingTime(window.closingTime);
        dto.setApplicationDatesVerified(window.verified);
        dto.setApplicationDatesSourceUrl(window.sourceUrl);
        dto.setApplicationDatesVerifiedAt(window.verifiedAt);
        dto.setDateClassification(window.classification);
        dto.setIntake(window.intake);
        dto.setCycleId(window.cycleId);
        dto.setOpportunityStatus(window.opportunityStatus);
        dto.setOpportunityStatusLabel(ApplicationStatusService.label(window.opportunityStatus));
        dto.setStatus(window.legacyStatus);
        dto.setLastUpdated(window.lastUpdated);
        return dto;
    }

    private static final class Window {
        Long cycleId;
        Long programmeId;
        LocalDate openingDate;
        LocalDate closingDate;
        LocalTime closingTime;
        boolean verified;
        String legacyStatus;
        String opportunityStatus;
        String classification;
        String applicationUrl;
        String sourceUrl;
        java.time.Instant verifiedAt;
        java.time.Instant lastUpdated;
        Integer academicYear;
        String intake;
    }
}
