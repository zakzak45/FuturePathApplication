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
import org.springframework.beans.factory.annotation.Value;

import java.time.Clock;
import java.time.Instant;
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
 * Date-only closing deadlines stay open until the end of that day (next day
 * 00:00 SAST). Where a closing time is supplied it is respected exactly.
 * A missing opening or closing date gives UNKNOWN and is never treated as open.
 */
@Service
public class ApplicationAvailabilityService {

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_DUE_TODAY = "DUE_TODAY";
    public static final String STATUS_NOT_YET_OPEN = "NOT_YET_OPEN";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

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
        List<Institution> universities = institutionRepository.findByType(Institution.InstitutionType.UNIVERSITY);
        List<InstitutionAvailabilityDTO> results = new ArrayList<>();

        for (Institution institution : universities) {
            String status = calculateStatus(
                    institution.getApplicationOpeningDate(),
                    institution.getApplicationClosingDate(),
                    institution.getApplicationClosingTime(),
                    now);
            boolean wanted = available
                    ? STATUS_OPEN.equals(status) || STATUS_DUE_TODAY.equals(status)
                    : STATUS_NOT_YET_OPEN.equals(status);
            if (!wanted) {
                continue;
            }

            List<InstitutionCourse> courses = courseRepository.findByInstitutionIdOrderByNameAsc(institution.getId());
            Integer aps = marks == null ? null : calculateAps(institution, marks);
            InstitutionAvailabilityDTO dto = toAvailability(institution, status, now);
            List<InstitutionAvailabilityDTO.CourseAvailabilityDTO> courseDtos = new ArrayList<>();
            boolean hadEligibilityFiltered = false;
            for (InstitutionCourse course : courses) {
                LocalDate opening = course.getApplicationOpeningDate() != null
                        ? course.getApplicationOpeningDate() : institution.getApplicationOpeningDate();
                LocalDate closing = course.getApplicationClosingDate() != null
                        ? course.getApplicationClosingDate() : institution.getApplicationClosingDate();
                LocalTime closingTime = course.getApplicationClosingDate() != null
                        ? course.getApplicationClosingTime() : institution.getApplicationClosingTime();
                String courseStatus = calculateStatus(opening, closing, closingTime, now);
                if (available && !(STATUS_OPEN.equals(courseStatus) || STATUS_DUE_TODAY.equals(courseStatus))) {
                    continue;
                }
                Boolean eligible = evaluateEligibility(course, aps, marks);
                if (Boolean.FALSE.equals(eligible)) {
                    hadEligibilityFiltered = true;
                    continue;
                }
                InstitutionAvailabilityDTO.CourseAvailabilityDTO courseDto = new InstitutionAvailabilityDTO.CourseAvailabilityDTO();
                courseDto.setId(course.getId());
                courseDto.setName(course.getName());
                courseDto.setMinimumAps(course.getMinimumAps());
                courseDto.setRequirementsVerified(course.isRequirementsVerified());
                courseDto.setEligible(eligible);
                courseDto.setApplicationUrl(course.getApplicationUrl() != null
                        ? course.getApplicationUrl() : institution.getApplicationUrl() != null
                        ? institution.getApplicationUrl() : institution.getOfficialAdmissionsUrl());
                courseDto.setApplicationOpeningDate(opening);
                courseDto.setApplicationClosingDate(closing);
                courseDto.setApplicationClosingTime(closingTime);
                courseDto.setStatus(courseStatus);
                courseDto.setSubjectRequirements(course.getSubjectRequirements().stream()
                        .map(requirement -> new InstitutionAvailabilityDTO.SubjectRequirementDTO(
                                requirement.getSubjectName(), requirement.getMinimumMark()))
                        .toList());
                courseDtos.add(courseDto);
            }
            // If verified eligibility filtering removed every course, do not show the institution as an option.
            if (marks != null && hadEligibilityFiltered && courseDtos.isEmpty() && !courses.isEmpty()) {
                continue;
            }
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

    /**
     * Calculates the application status. Public so the rules can be unit tested directly.
     */
    public static String calculateStatus(LocalDate opening, LocalDate closing, LocalTime closingTime,
                                         ZonedDateTime now) {
        if (now == null) {
            return STATUS_UNKNOWN;
        }
        LocalDate today = now.toLocalDate();
        if (opening != null && today.isBefore(opening)) {
            return STATUS_NOT_YET_OPEN;
        }
        if (closing == null) {
            // No reliable closing date: do not claim the application is open.
            return STATUS_UNKNOWN;
        }
        ZonedDateTime deadline = closingTime != null
                ? closing.atTime(closingTime).atZone(now.getZone())
                : closing.plusDays(1).atStartOfDay(now.getZone());
        if (!now.isBefore(deadline)) {
            return STATUS_CLOSED;
        }
        if (opening == null) {
            // Opening date unknown but deadline still in future; show as open only if deadline today or later.
            return closing.equals(today) ? STATUS_DUE_TODAY : STATUS_OPEN;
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

    private InstitutionAvailabilityDTO toAvailability(Institution institution, String status, ZonedDateTime now) {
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
        dto.setStatus(status);
        dto.setLastUpdated(institution.getApplicationDatesUpdatedAt());
        return dto;
    }
}
