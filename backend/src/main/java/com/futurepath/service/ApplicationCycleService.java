package com.futurepath.service;

import com.futurepath.dto.ApplicationCycleDTO;
import com.futurepath.dto.ApplicationCycleRequest;
import com.futurepath.dto.AdmissionsCalendarEntryRequest;
import com.futurepath.dto.InstitutionApplicationsDTO;
import com.futurepath.entity.ApplicationDateHistory;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.repository.ApplicationDateHistoryRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Manages institution application cycles: create, verify, correct and unverify.
 * Records are never deleted. Every change is written to the audit history.
 */
@Service
public class ApplicationCycleService {

    public static final String INTAKE_MAIN = "MAIN";
    public static final String INTAKE_MIDYEAR = "MIDYEAR";
    public static final String INTAKE_LATE = "LATE";
    public static final String INTAKE_POSTGRADUATE = "POSTGRADUATE";
    private static final Set<String> ALLOWED_INTAKES =
            Set.of(INTAKE_MAIN, INTAKE_MIDYEAR, INTAKE_LATE, INTAKE_POSTGRADUATE);

    private final InstitutionApplicationCycleRepository cycleRepository;
    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository courseRepository;
    private final ApplicationDateHistoryRepository historyRepository;
    private final ApplicationNotificationService notificationService;
    private final Clock clock;

    public ApplicationCycleService(
            InstitutionApplicationCycleRepository cycleRepository,
            InstitutionRepository institutionRepository,
            InstitutionCourseRepository courseRepository,
            ApplicationDateHistoryRepository historyRepository,
            ApplicationNotificationService notificationService,
            Clock clock) {
        this.cycleRepository = cycleRepository;
        this.institutionRepository = institutionRepository;
        this.courseRepository = courseRepository;
        this.historyRepository = historyRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public InstitutionApplicationsDTO getForInstitution(Long institutionId) {
        Institution institution = institutionRepository.findById(institutionId)
                .orElseThrow(() -> new IllegalArgumentException("Institution was not found"));
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<InstitutionApplicationCycle> cycles =
                cycleRepository.findByInstitutionIdOrderByAcademicYearDescIntakeAscOpeningDateAsc(institutionId);
        InstitutionApplicationsDTO dto = new InstitutionApplicationsDTO();
        dto.setInstitutionId(institution.getId());
        dto.setName(institution.getName());
        dto.setCode(institution.getCode());
        dto.setType(institution.getType() == null ? null : institution.getType().name());
        dto.setProvince(institution.getProvince());
        dto.setWebsiteUrl(institution.getWebsiteUrl());
        dto.setOfficialAdmissionsUrl(institution.getOfficialAdmissionsUrl());
        dto.setApplicationUrl(institution.getApplicationUrl() != null
                ? institution.getApplicationUrl() : institution.getOfficialAdmissionsUrl());
        List<ApplicationCycleDTO> cycleDtos = cycles.stream()
                .map(cycle -> toDto(cycle, institution, now))
                .sorted(Comparator.comparing(ApplicationCycleDTO::getAcademicYear,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ApplicationCycleDTO::getOpeningDate,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        dto.setCycles(cycleDtos);
        int currentYear = now.getYear();
        boolean hasCurrentOrFuture = cycles.stream()
                .anyMatch(cycle -> cycle.getAcademicYear() != null && cycle.getAcademicYear() >= currentYear);
        dto.setUnannounced(!hasCurrentOrFuture);
        Integer nextYear = cycles.stream()
                .map(InstitutionApplicationCycle::getAcademicYear)
                .filter(year -> year != null)
                .max(Integer::compareTo)
                .map(year -> Math.max(year, currentYear))
                .orElse(currentYear);
        dto.setNextAcademicYear(nextYear);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<ApplicationCycleDTO> listByInstitution(Long institutionId) {
        Institution institution = institutionRepository.findById(institutionId)
                .orElseThrow(() -> new IllegalArgumentException("Institution was not found"));
        ZonedDateTime now = ZonedDateTime.now(clock);
        return cycleRepository.findByInstitutionIdOrderByAcademicYearDescIntakeAscOpeningDateAsc(institutionId)
                .stream().map(cycle -> toDto(cycle, institution, now)).toList();
    }

    @Transactional
    public ApplicationCycleDTO create(Long institutionId, ApplicationCycleRequest request, Long actorId) {
        Institution institution = institutionRepository.findById(institutionId)
                .orElseThrow(() -> new IllegalArgumentException("Institution was not found"));
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setInstitution(institution);
        applyRequest(cycle, request);
        Instant now = clock.instant();
        cycle.setCreatedAt(now);
        cycle.setLastUpdatedAt(now);
        String scopeKey = scopeKey(cycle);
        if (cycleRepository.existsByScopeKeyAndIdNot(scopeKey, -1L)) {
            throw new IllegalArgumentException("An application cycle with the same year, intake and scope already exists");
        }
        cycle.setScopeKey(scopeKey);
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, null, actorId, defaultReason(request, "Application cycle created."));
        syncLegacyIfGeneral(saved);
        return toDto(saved, institution, ZonedDateTime.now(clock));
    }

    @Transactional
    public ApplicationCycleDTO update(Long cycleId, ApplicationCycleRequest request, Long actorId) {
        InstitutionApplicationCycle cycle = load(cycleId);
        Snapshot before = new Snapshot(cycle);
        applyRequest(cycle, request);
        String scopeKey = scopeKey(cycle);
        if (cycleRepository.existsByScopeKeyAndIdNot(scopeKey, cycle.getId())) {
            throw new IllegalArgumentException("An application cycle with the same year, intake and scope already exists");
        }
        cycle.setScopeKey(scopeKey);
        cycle.setLastUpdatedAt(clock.instant());
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, before, actorId, defaultReason(request, "Application cycle updated."));
        syncLegacyIfGeneral(saved);
        return toDto(saved, saved.getInstitution(), ZonedDateTime.now(clock));
    }

    /** Marks a cycle as officially verified. Used for EXPECTED/UNVERIFIED -> VERIFIED. */
    @Transactional
    public ApplicationCycleDTO verify(Long cycleId, ApplicationCycleRequest request, Long actorId) {
        InstitutionApplicationCycle cycle = load(cycleId);
        Snapshot before = new Snapshot(cycle);
        if (request != null) {
            if (request.getOpeningDate() != null) cycle.setOpeningDate(request.getOpeningDate());
            if (request.getClosingDate() != null) cycle.setClosingDate(request.getClosingDate());
            if (request.getClosingTime() != null) cycle.setClosingTime(request.getClosingTime());
            if (hasText(request.getSourceUrl())) cycle.setSourceUrl(request.getSourceUrl().trim());
            if (hasText(request.getApplicationUrl())) cycle.setApplicationUrl(request.getApplicationUrl().trim());
            if (request.getSourcePublishedAt() != null) cycle.setSourcePublishedAt(request.getSourcePublishedAt());
        }
        validateDates(cycle);
        cycle.setDateClassification(DateClassification.VERIFIED);
        cycle.setVerificationStatus(VerificationStatus.VERIFIED);
        cycle.setLastCheckedAt(clock.instant());
        cycle.setLastUpdatedAt(clock.instant());
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, before, actorId,
                request == null ? "Marked as officially verified." : defaultReason(request, "Marked as officially verified."));
        syncLegacyIfGeneral(saved);
        notifyDeadlineChange(saved, before);
        return toDto(saved, saved.getInstitution(), ZonedDateTime.now(clock));
    }

    /** Corrects dates or classification. A reason is required. History is kept. */
    @Transactional
    public ApplicationCycleDTO correct(Long cycleId, ApplicationCycleRequest request, Long actorId) {
        if (request == null || !hasText(request.getReason())) {
            throw new IllegalArgumentException("A reason is required to correct an application cycle");
        }
        InstitutionApplicationCycle cycle = load(cycleId);
        Snapshot before = new Snapshot(cycle);
        applyRequest(cycle, request);
        cycle.setLastUpdatedAt(clock.instant());
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, before, actorId, request.getReason().trim());
        syncLegacyIfGeneral(saved);
        notifyDeadlineChange(saved, before);
        return toDto(saved, saved.getInstitution(), ZonedDateTime.now(clock));
    }

    /** Marks a cycle as unverified after a source is withdrawn or becomes unreliable. */
    @Transactional
    public ApplicationCycleDTO unverify(Long cycleId, String reason, Long actorId) {
        if (!hasText(reason)) {
            throw new IllegalArgumentException("A reason is required to mark a cycle as unverified");
        }
        InstitutionApplicationCycle cycle = load(cycleId);
        Snapshot before = new Snapshot(cycle);
        cycle.setVerificationStatus(VerificationStatus.UNVERIFIED);
        cycle.setLastCheckedAt(clock.instant());
        cycle.setLastUpdatedAt(clock.instant());
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, before, actorId, reason.trim());
        return toDto(saved, saved.getInstitution(), ZonedDateTime.now(clock));
    }

    @Transactional
    public Map<String, Object> importExpectedCalendar(int academicYear,
                                                       List<AdmissionsCalendarEntryRequest> entries) {
        if (academicYear != 2027) {
            throw new IllegalArgumentException("The available baseline calendar is for academic year 2027");
        }
        if (entries == null) {
            throw new IllegalArgumentException("Calendar entries are required");
        }

        int created = 0;
        int updated = 0;
        int skippedVerified = 0;
        List<String> missingInstitutions = new ArrayList<>();
        Instant now = clock.instant();

        for (AdmissionsCalendarEntryRequest entry : entries) {
            if (entry == null || !hasText(entry.institutionName())) {
                throw new IllegalArgumentException("Every calendar entry needs an institution name");
            }
            if (entry.openingDate() == null && entry.closingDate() == null) {
                throw new IllegalArgumentException("Every calendar entry needs an opening or closing date");
            }
            validateUrl(entry.sourceUrl(), "Official source URL");
            validateUrl(entry.applicationUrl(), "Application URL");

            Institution institution = institutionRepository.findByNameIgnoreCase(entry.institutionName().trim())
                    .orElse(null);
            if (institution == null) {
                missingInstitutions.add(entry.institutionName().trim());
                continue;
            }

            InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
            cycle.setInstitution(institution);
            cycle.setAcademicYear(academicYear);
            cycle.setIntake(INTAKE_MAIN);
            cycle.setScopeKey(scopeKey(cycle));
            InstitutionApplicationCycle existing = cycleRepository.findByScopeKey(cycle.getScopeKey()).orElse(null);
            if (existing != null && existing.getDateClassification() == DateClassification.VERIFIED
                    && existing.getVerificationStatus() == VerificationStatus.VERIFIED) {
                skippedVerified++;
                continue;
            }

            Snapshot before = existing == null ? null : new Snapshot(existing);
            if (existing != null) {
                cycle = existing;
            } else {
                cycle.setCreatedAt(now);
            }

            cycle.setOpeningDate(entry.openingDate());
            cycle.setClosingDate(entry.closingDate());
            cycle.setSourceUrl(trimToNull(entry.sourceUrl()));
            if (hasText(entry.applicationUrl())) {
                cycle.setApplicationUrl(entry.applicationUrl().trim());
            }
            cycle.setDateClassification(DateClassification.UNVERIFIED);
            cycle.setVerificationStatus(VerificationStatus.UNVERIFIED);
            cycle.setLastCheckedAt(null);
            cycle.setLastUpdatedAt(now);
            validateDates(cycle);

            InstitutionApplicationCycle saved = cycleRepository.save(cycle);
            recordHistory(saved, before, null,
                    "Imported 2027 admissions baseline; official verification is pending.");
            if (before == null) {
                created++;
            } else {
                updated++;
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("academicYear", academicYear);
        summary.put("created", created);
        summary.put("updated", updated);
        summary.put("skippedVerified", skippedVerified);
        summary.put("missingInstitutionCount", missingInstitutions.size());
        summary.put("missingInstitutions", missingInstitutions);
        return summary;
    }

    @Transactional
    public boolean syncOfficialCycle(Institution institution, int academicYear, LocalDate openingDate,
                                     LocalDate closingDate, String sourceUrl, String applicationUrl) {
        if (institution == null || institution.getId() == null) {
            throw new IllegalArgumentException("A saved institution is required");
        }
        if (academicYear < 2020 || academicYear > 2100) {
            throw new IllegalArgumentException("Academic year must be between 2020 and 2100");
        }
        validateUrl(sourceUrl, "Official source URL");
        validateUrl(applicationUrl, "Application URL");

        InstitutionApplicationCycle key = new InstitutionApplicationCycle();
        key.setInstitution(institution);
        key.setAcademicYear(academicYear);
        key.setIntake(INTAKE_MAIN);
        key.setScopeKey(scopeKey(key));
        InstitutionApplicationCycle existing = cycleRepository.findByScopeKey(key.getScopeKey()).orElse(null);
        Snapshot before = existing == null ? null : new Snapshot(existing);
        InstitutionApplicationCycle cycle = existing == null ? key : existing;
        Instant now = clock.instant();
        LocalDate effectiveOpeningDate = openingDate != null ? openingDate : cycle.getOpeningDate();
        if (effectiveOpeningDate != null && closingDate != null && closingDate.isBefore(effectiveOpeningDate)) {
            throw new IllegalArgumentException("The discovered closing date conflicts with the existing opening date");
        }
        boolean changed = existing == null
                || !Objects.equals(cycle.getOpeningDate(), effectiveOpeningDate)
                || !Objects.equals(cycle.getClosingDate(), closingDate)
                || !Objects.equals(cycle.getSourceUrl(), sourceUrl)
                || !Objects.equals(cycle.getDateClassification(), DateClassification.VERIFIED)
                || !Objects.equals(cycle.getVerificationStatus(), VerificationStatus.VERIFIED);

        cycle.setOpeningDate(effectiveOpeningDate);
        cycle.setClosingDate(closingDate);
        cycle.setSourceUrl(trimToNull(sourceUrl));
        if (hasText(applicationUrl)) {
            cycle.setApplicationUrl(applicationUrl.trim());
        }
        cycle.setDateClassification(DateClassification.VERIFIED);
        cycle.setVerificationStatus(VerificationStatus.VERIFIED);
        cycle.setLastCheckedAt(now);
        cycle.setLastUpdatedAt(changed ? now : cycle.getLastUpdatedAt());
        if (existing == null) {
            cycle.setCreatedAt(now);
        }
        validateDates(cycle);

        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        if (changed) {
            recordHistory(saved, before, null,
                    "Dates confirmed from the official source for academic year " + academicYear + ".");
        }
        syncLegacyIfGeneral(saved);
        if (before != null) {
            notifyDeadlineChange(saved, before);
        }
        return changed;
    }

    /**
     * Copies existing flat institution and course dates into cycle records when an
     * institution has no cycles yet. Existing data is kept as read fallback.
     */
    @Transactional
    public int backfillLegacy() {
        int created = 0;
        Instant now = clock.instant();
        for (Institution institution : institutionRepository.findAll()) {
            if (cycleRepository.countByInstitutionId(institution.getId()) > 0) {
                continue;
            }
            boolean hasDates = institution.getApplicationOpeningDate() != null
                    || institution.getApplicationClosingDate() != null;
            if (!hasDates) {
                continue;
            }
            InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
            cycle.setInstitution(institution);
            cycle.setAcademicYear(institution.getAcademicYear() != null
                    ? institution.getAcademicYear() : now.atZone(ApplicationStatusService.SOUTH_AFRICA).getYear());
            cycle.setIntake(INTAKE_MAIN);
            cycle.setOpeningDate(institution.getApplicationOpeningDate());
            cycle.setClosingDate(institution.getApplicationClosingDate());
            cycle.setClosingTime(institution.getApplicationClosingTime());
            cycle.setApplicationUrl(trimToNull(institution.getApplicationUrl()));
            cycle.setSourceUrl(trimToNull(institution.getApplicationDatesSourceUrl()) != null
                    ? institution.getApplicationDatesSourceUrl()
                    : trimToNull(institution.getOfficialAdmissionsUrl()));
            boolean verified = institution.isApplicationDatesVerified();
            cycle.setDateClassification(verified ? DateClassification.VERIFIED : DateClassification.UNVERIFIED);
            cycle.setVerificationStatus(verified ? VerificationStatus.VERIFIED : VerificationStatus.UNVERIFIED);
            cycle.setLastCheckedAt(institution.getApplicationDatesVerifiedAt());
            cycle.setLastUpdatedAt(institution.getApplicationDatesUpdatedAt() != null
                    ? institution.getApplicationDatesUpdatedAt() : now);
            cycle.setCreatedAt(now);
            cycle.setScopeKey(scopeKey(cycle));
            if (!cycleRepository.existsByScopeKeyAndIdNot(cycle.getScopeKey(), -1L)) {
                cycleRepository.save(cycle);
                created++;
            }
            for (InstitutionCourse course : courseRepository.findByInstitutionIdOrderByNameAsc(institution.getId())) {
                boolean hasCourseDates = course.getApplicationOpeningDate() != null
                        || course.getApplicationClosingDate() != null;
                if (!hasCourseDates) {
                    continue;
                }
                InstitutionApplicationCycle courseCycle = new InstitutionApplicationCycle();
                courseCycle.setInstitution(institution);
                courseCycle.setAcademicYear(cycle.getAcademicYear());
                courseCycle.setIntake(INTAKE_MAIN);
                courseCycle.setProgrammeId(course.getId());
                courseCycle.setProgrammeName(course.getName());
                courseCycle.setOpeningDate(course.getApplicationOpeningDate() != null
                        ? course.getApplicationOpeningDate() : institution.getApplicationOpeningDate());
                courseCycle.setClosingDate(course.getApplicationClosingDate() != null
                        ? course.getApplicationClosingDate() : institution.getApplicationClosingDate());
                courseCycle.setClosingTime(course.getApplicationClosingTime() != null
                        ? course.getApplicationClosingTime() : institution.getApplicationClosingTime());
                courseCycle.setApplicationUrl(course.getApplicationUrl() != null
                        ? course.getApplicationUrl() : cycle.getApplicationUrl());
                courseCycle.setSourceUrl(trimToNull(course.getApplicationDatesSourceUrl()) != null
                        ? course.getApplicationDatesSourceUrl() : cycle.getSourceUrl());
                boolean courseVerified = course.isApplicationDatesVerified();
                courseCycle.setDateClassification(courseVerified
                        ? DateClassification.VERIFIED : DateClassification.UNVERIFIED);
                courseCycle.setVerificationStatus(courseVerified
                        ? VerificationStatus.VERIFIED : VerificationStatus.UNVERIFIED);
                courseCycle.setLastCheckedAt(course.getApplicationDatesVerifiedAt());
                courseCycle.setLastUpdatedAt(now);
                courseCycle.setCreatedAt(now);
                courseCycle.setScopeKey(scopeKey(courseCycle));
                if (!cycleRepository.existsByScopeKeyAndIdNot(courseCycle.getScopeKey(), -1L)) {
                    cycleRepository.save(courseCycle);
                    created++;
                }
            }
        }
        return created;
    }

    public ApplicationCycleDTO toDto(InstitutionApplicationCycle cycle, Institution institution, ZonedDateTime now) {
        ApplicationCycleDTO dto = new ApplicationCycleDTO();
        Institution owner = institution != null ? institution : cycle.getInstitution();
        dto.setId(cycle.getId());
        dto.setInstitutionId(owner != null ? owner.getId() : null);
        dto.setInstitutionName(owner != null ? owner.getName() : null);
        dto.setInstitutionCode(owner != null ? owner.getCode() : null);
        dto.setInstitutionType(owner != null && owner.getType() != null ? owner.getType().name() : null);
        dto.setProvince(owner != null ? owner.getProvince() : null);
        dto.setAcademicYear(cycle.getAcademicYear());
        dto.setIntake(cycle.getIntake());
        dto.setProgrammeId(cycle.getProgrammeId());
        dto.setProgrammeName(cycle.getProgrammeName());
        dto.setFaculty(cycle.getFaculty());
        dto.setCampus(cycle.getCampus());
        dto.setOpeningDate(cycle.getOpeningDate());
        dto.setClosingDate(cycle.getClosingDate());
        dto.setClosingTime(cycle.getClosingTime());
        dto.setTimezone(cycle.getTimezone());
        dto.setSourceUrl(cycle.getSourceUrl());
        dto.setApplicationUrl(ApplicationAvailabilityService.isValidApplicationUrl(cycle.getApplicationUrl())
                ? cycle.getApplicationUrl()
                : owner != null ? resolveOwnerUrl(owner) : null);
        dto.setDateClassification(cycle.getDateClassification() == null ? null : cycle.getDateClassification().name());
        dto.setVerificationStatus(cycle.getVerificationStatus() == null ? null : cycle.getVerificationStatus().name());
        dto.setSourcePublishedAt(cycle.getSourcePublishedAt());
        dto.setLastCheckedAt(cycle.getLastCheckedAt());
        dto.setLastUpdatedAt(cycle.getLastUpdatedAt());
        String status = ApplicationStatusService.calculate(cycle, now);
        dto.setStatus(status);
        dto.setStatusLabel(ApplicationStatusService.label(status));
        dto.setGroup(groupFor(status));
        return dto;
    }

    public static String groupFor(String status) {
        if (ApplicationStatusService.CLOSED.equals(status)) return "HISTORICAL";
        if (ApplicationStatusService.EXPECTED.equals(status)) return "EXPECTED";
        if (ApplicationStatusService.UNVERIFIED.equals(status)) return "UNANNOUNCED";
        if (ApplicationStatusService.OPENING_SOON.equals(status)
                || ApplicationStatusService.UPCOMING.equals(status)) return "UPCOMING_VERIFIED";
        return "CURRENT";
    }

    private String resolveOwnerUrl(Institution owner) {
        if (ApplicationAvailabilityService.isValidApplicationUrl(owner.getApplicationUrl())) {
            return owner.getApplicationUrl();
        }
        if (ApplicationAvailabilityService.isValidApplicationUrl(owner.getOfficialAdmissionsUrl())) {
            return owner.getOfficialAdmissionsUrl();
        }
        return null;
    }

    private InstitutionApplicationCycle load(Long cycleId) {
        return cycleRepository.findById(cycleId)
                .orElseThrow(() -> new IllegalArgumentException("Application cycle was not found"));
    }

    private void applyRequest(InstitutionApplicationCycle cycle, ApplicationCycleRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Application cycle details are required");
        }
        if (request.getAcademicYear() != null) {
            if (request.getAcademicYear() < 2020 || request.getAcademicYear() > 2100) {
                throw new IllegalArgumentException("Academic year must be between 2020 and 2100");
            }
            cycle.setAcademicYear(request.getAcademicYear());
        }
        if (cycle.getAcademicYear() == null) {
            throw new IllegalArgumentException("Academic year is required");
        }
        String intake = hasText(request.getIntake())
                ? request.getIntake().trim().toUpperCase(Locale.ROOT) : INTAKE_MAIN;
        if (!ALLOWED_INTAKES.contains(intake)) {
            throw new IllegalArgumentException("Intake must be MAIN, MIDYEAR, LATE or POSTGRADUATE");
        }
        cycle.setIntake(intake);
        cycle.setProgrammeId(request.getProgrammeId());
        cycle.setProgrammeName(trimToNull(request.getProgrammeName()));
        cycle.setFaculty(trimToNull(request.getFaculty()));
        cycle.setCampus(trimToNull(request.getCampus()));
        cycle.setOpeningDate(request.getOpeningDate());
        cycle.setClosingDate(request.getClosingDate());
        cycle.setClosingTime(request.getClosingTime());
        cycle.setSourceUrl(trimToNull(request.getSourceUrl()));
        cycle.setApplicationUrl(trimToNull(request.getApplicationUrl()));
        cycle.setSourcePublishedAt(request.getSourcePublishedAt());
        String classification = hasText(request.getDateClassification())
                ? request.getDateClassification().trim().toUpperCase(Locale.ROOT) : null;
        if (classification != null) {
            try {
                cycle.setDateClassification(DateClassification.valueOf(classification));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException(
                        "Date classification must be VERIFIED, EXPECTED, HISTORICAL or UNVERIFIED");
            }
        }
        if (cycle.getDateClassification() == null) {
            cycle.setDateClassification(DateClassification.EXPECTED);
        }
        String verification = hasText(request.getVerificationStatus())
                ? request.getVerificationStatus().trim().toUpperCase(Locale.ROOT) : null;
        if (verification != null) {
            try {
                cycle.setVerificationStatus(VerificationStatus.valueOf(verification));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Verification status must be VERIFIED, UNVERIFIED or PENDING");
            }
        }
        if (cycle.getVerificationStatus() == null) {
            // Only an explicitly verified classification can be verified by default.
            cycle.setVerificationStatus(cycle.getDateClassification() == DateClassification.VERIFIED
                    ? VerificationStatus.VERIFIED : VerificationStatus.UNVERIFIED);
        }
        // Expected dates must never be marked as verified.
        if (cycle.getDateClassification() == DateClassification.EXPECTED
                && cycle.getVerificationStatus() == VerificationStatus.VERIFIED) {
            cycle.setVerificationStatus(VerificationStatus.UNVERIFIED);
        }
        validateDates(cycle);
        validateUrl(cycle.getSourceUrl(), "Official source URL");
        validateUrl(cycle.getApplicationUrl(), "Application URL");
    }

    private void validateDates(InstitutionApplicationCycle cycle) {
        if (cycle.getOpeningDate() != null && cycle.getClosingDate() != null
                && cycle.getClosingDate().isBefore(cycle.getOpeningDate())) {
            throw new IllegalArgumentException("The closing date cannot be before the opening date");
        }
        if (cycle.getClosingTime() != null && cycle.getClosingDate() == null) {
            throw new IllegalArgumentException("A closing time needs a closing date");
        }
    }

    private void validateUrl(String value, String fieldName) {
        if (!hasText(value)) {
            return;
        }
        try {
            URI uri = URI.create(value.trim());
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException(fieldName + " must be a valid http or https address");
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(fieldName + " must be a valid http or https address");
        }
    }

    private void syncLegacyIfGeneral(InstitutionApplicationCycle cycle) {
        boolean isGeneral = cycle.getProgrammeId() == null && cycle.getFaculty() == null && cycle.getCampus() == null;
        if (!isGeneral || cycle.getDateClassification() != DateClassification.VERIFIED
                || cycle.getVerificationStatus() != VerificationStatus.VERIFIED) {
            return;
        }
        Institution institution = cycle.getInstitution();
        if (institution == null) {
            return;
        }
        institution.setApplicationOpeningDate(cycle.getOpeningDate());
        institution.setApplicationClosingDate(cycle.getClosingDate());
        institution.setApplicationClosingTime(cycle.getClosingTime());
        institution.setAcademicYear(cycle.getAcademicYear());
        if (hasText(cycle.getApplicationUrl())) {
            institution.setApplicationUrl(cycle.getApplicationUrl());
        }
        institution.setApplicationDatesVerified(true);
        institution.setApplicationDatesVerifiedAt(cycle.getLastCheckedAt() != null
                ? cycle.getLastCheckedAt() : clock.instant());
        institution.setApplicationDatesUpdatedAt(clock.instant());
        if (hasText(cycle.getSourceUrl())) {
            institution.setApplicationDatesSourceUrl(cycle.getSourceUrl());
        }
        institutionRepository.save(institution);
    }

    private void notifyDeadlineChange(InstitutionApplicationCycle cycle, Snapshot before) {
        LocalDate oldClosing = before.closingDate;
        LocalTime oldTime = before.closingTime;
        boolean deadlineChanged = !Objects.equals(oldClosing, cycle.getClosingDate())
                || !Objects.equals(oldTime, cycle.getClosingTime());
        boolean nowVerified = cycle.getDateClassification() == DateClassification.VERIFIED
                && cycle.getVerificationStatus() == VerificationStatus.VERIFIED;
        if (deadlineChanged && nowVerified) {
            notificationService.handleDeadlineChanged(cycle, oldClosing, oldTime);
        } else if (!nowVerified) {
            notificationService.cancelPendingForCycle(cycle.getId());
        }
    }

    private void recordHistory(InstitutionApplicationCycle cycle, Snapshot before, Long actorId, String reason) {
        ApplicationDateHistory history = new ApplicationDateHistory();
        history.setCycleId(cycle.getId());
        history.setInstitutionId(cycle.getInstitution() != null ? cycle.getInstitution().getId() : null);
        history.setChangedByUserId(actorId);
        if (before != null) {
            history.setPreviousOpeningDate(before.openingDate);
            history.setPreviousClosingDate(before.closingDate);
            history.setPreviousClosingTime(before.closingTime);
            history.setPreviousClassification(before.classification);
            history.setPreviousVerificationStatus(before.verificationStatus);
        }
        history.setNewOpeningDate(cycle.getOpeningDate());
        history.setNewClosingDate(cycle.getClosingDate());
        history.setNewClosingTime(cycle.getClosingTime());
        history.setNewClassification(cycle.getDateClassification() == null
                ? null : cycle.getDateClassification().name());
        history.setNewVerificationStatus(cycle.getVerificationStatus() == null
                ? null : cycle.getVerificationStatus().name());
        history.setReason(reason == null ? null : reason.length() > 1000 ? reason.substring(0, 1000) : reason);
        history.setChangedAt(clock.instant());
        historyRepository.save(history);
    }

    public static String scopeKey(InstitutionApplicationCycle cycle) {
        Long institutionId = cycle.getInstitution() != null ? cycle.getInstitution().getId() : null;
        String key = (institutionId == null ? "0" : institutionId.toString())
                + "|" + cycle.getAcademicYear()
                + "|" + normalize(cycle.getIntake())
                + "|" + (cycle.getProgrammeId() == null ? "0" : cycle.getProgrammeId())
                + "|" + normalize(cycle.getFaculty())
                + "|" + normalize(cycle.getCampus());
        return key.length() > 400 ? key.substring(0, 400) : key;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String defaultReason(ApplicationCycleRequest request, String fallback) {
        return request != null && hasText(request.getReason()) ? request.getReason().trim() : fallback;
    }

    private static final class Snapshot {
        final LocalDate openingDate;
        final LocalDate closingDate;
        final LocalTime closingTime;
        final String classification;
        final String verificationStatus;

        Snapshot(InstitutionApplicationCycle cycle) {
            this.openingDate = cycle.getOpeningDate();
            this.closingDate = cycle.getClosingDate();
            this.closingTime = cycle.getClosingTime();
            this.classification = cycle.getDateClassification() == null
                    ? null : cycle.getDateClassification().name();
            this.verificationStatus = cycle.getVerificationStatus() == null
                    ? null : cycle.getVerificationStatus().name();
        }
    }
}
