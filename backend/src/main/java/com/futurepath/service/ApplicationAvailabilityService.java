package com.futurepath.service;

import com.futurepath.dto.InstitutionAvailabilityDTO;
import com.futurepath.entity.ApsMarkBand;
import com.futurepath.entity.CourseSubjectRequirement;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.StudentSubjectMark;
import com.futurepath.repository.ApplicationRequestRepository;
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
import java.util.List;
import java.util.Locale;

/**
 * Authoritative application availability and ranking logic.
 * All date comparisons use Africa/Johannesburg time.
 *
 * Status rules:
 * - OPEN: the application period has started and the verified closing deadline has not passed.
 * - DUE_TODAY: a refinement of OPEN where the verified deadline is later today.
 * - UPCOMING: the verified opening date is in the future.
 * - CLOSED: the verified closing date has passed.
 * - UNVERIFIED: reliable dates or a verified state cannot be established. Never shown as open.
 *
 * Date-only closing deadlines stay open until the end of that day (next day
 * 00:00 SAST). Where a closing time is supplied it is respected exactly.
 * A missing opening date means the start of the period cannot be confirmed,
 * so a future deadline is UNVERIFIED until the opening date is known.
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
    private final Clock clock;

    public ApplicationAvailabilityService(
            InstitutionRepository institutionRepository,
            InstitutionCourseRepository courseRepository,
            ApplicationRequestRepository requestRepository,
            Clock clock) {
        this.institutionRepository = institutionRepository;
        this.courseRepository = courseRepository;
        this.requestRepository = requestRepository;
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
        // Include every post-school institution type: universities, universities of
        // technology, TVET colleges and the Central Applications Office.
        List<Institution> universities = institutionRepository.findAll();
        List<InstitutionAvailabilityDTO> results = new ArrayList<>();

        for (Institution institution : universities) {
            boolean institutionVerified = institution.isApplicationDatesVerified();
            String institutionStatus = calculateStatus(
                    institution.getApplicationOpeningDate(),
                    institution.getApplicationClosingDate(),
                    institution.getApplicationClosingTime(),
                    institutionVerified,
                    now);
            boolean institutionWanted = available
                    ? isOpen(institutionStatus)
                    : STATUS_UPCOMING.equals(institutionStatus);

            List<InstitutionCourse> courses = courseRepository.findByInstitutionIdOrderByNameAsc(institution.getId());
            Integer aps = marks == null ? null : calculateAps(institution, marks);
            List<InstitutionAvailabilityDTO.CourseAvailabilityDTO> courseDtos = new ArrayList<>();
            boolean hadEligibilityFiltered = false;
            boolean anyCourseWanted = false;
            String preferredCourseStatus = null;

            for (InstitutionCourse course : courses) {
                boolean hasOwnDates = course.getApplicationOpeningDate() != null
                        || course.getApplicationClosingDate() != null;
                LocalDate opening = hasOwnDates && course.getApplicationOpeningDate() != null
                        ? course.getApplicationOpeningDate() : institution.getApplicationOpeningDate();
                LocalDate closing = hasOwnDates && course.getApplicationClosingDate() != null
                        ? course.getApplicationClosingDate() : institution.getApplicationClosingDate();
                LocalTime closingTime = hasOwnDates && course.getApplicationClosingDate() != null
                        ? course.getApplicationClosingTime() : institution.getApplicationClosingTime();
                boolean verified = hasOwnDates ? course.isApplicationDatesVerified() : institutionVerified;
                String courseStatus = calculateStatus(opening, closing, closingTime, verified, now);
                String applicationUrl = resolveApplicationUrl(course, institution);

                boolean courseWanted = available
                        ? isOpen(courseStatus) && isValidApplicationUrl(applicationUrl)
                        : STATUS_UPCOMING.equals(courseStatus);
                if (!courseWanted) {
                    continue;
                }
                anyCourseWanted = true;
                if (preferredCourseStatus == null) {
                    preferredCourseStatus = courseStatus;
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
                courseDto.setApplicationUrl(applicationUrl);
                courseDto.setApplicationOpeningDate(opening);
                courseDto.setApplicationClosingDate(closing);
                courseDto.setApplicationClosingTime(closingTime);
                courseDto.setStatus(courseStatus);
                courseDto.setApplicationDatesVerified(verified);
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
            if (!institutionWanted && !anyCourseWanted) {
                continue;
            }
            if (available && courseDtos.isEmpty() && !(institutionWanted && courses.isEmpty())) {
                continue;
            }

            InstitutionAvailabilityDTO dto = toAvailability(institution, now);
            dto.setStatus(institutionWanted ? institutionStatus : preferredCourseStatus);
            dto.setCourses(courseDtos);
            results.add(dto);
        }

        Comparator<InstitutionAvailabilityDTO> ordering = Comparator
                .comparingInt((InstitutionAvailabilityDTO item) ->
                        STATUS_DUE_TODAY.equals(item.getStatus()) ? 0 : 1)
                .thenComparing(item -> item.getApplicationClosingDate(),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(InstitutionAvailabilityDTO::getName, String.CASE_INSENSITIVE_ORDER);
        results.sort(ordering);
        return results;
    }

    private static boolean isOpen(String status) {
        return STATUS_OPEN.equals(status) || STATUS_DUE_TODAY.equals(status);
    }

    private static String resolveApplicationUrl(InstitutionCourse course, Institution institution) {
        if (course.getApplicationUrl() != null && !course.getApplicationUrl().isBlank()) {
            return course.getApplicationUrl();
        }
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
     * Calculates the application status. Public so the rules can be unit tested directly.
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
            // Requirements are not verified, so eligibility cannot be determined reliably.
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

    private InstitutionAvailabilityDTO toAvailability(Institution institution, ZonedDateTime now) {
        InstitutionAvailabilityDTO dto = new InstitutionAvailabilityDTO();
        dto.setId(institution.getId());
        dto.setName(institution.getName());
        dto.setCode(institution.getCode());
        dto.setType(institution.getType() == null ? null : institution.getType().name());
        dto.setAcademicYear(institution.getAcademicYear() == null ? null : String.valueOf(institution.getAcademicYear()));
        dto.setApplicationUrl(institution.getApplicationUrl() != null
                ? institution.getApplicationUrl() : institution.getOfficialAdmissionsUrl());
        dto.setApplicationOpeningDate(institution.getApplicationOpeningDate());
        dto.setApplicationClosingDate(institution.getApplicationClosingDate());
        dto.setApplicationClosingTime(institution.getApplicationClosingTime());
        dto.setApplicationDatesVerified(institution.isApplicationDatesVerified());
        dto.setApplicationDatesSourceUrl(institution.getApplicationDatesSourceUrl());
        dto.setApplicationDatesVerifiedAt(institution.getApplicationDatesVerifiedAt());
        dto.setStatus(STATUS_UNVERIFIED);
        dto.setLastUpdated(institution.getApplicationDatesUpdatedAt());
        return dto;
    }
}
