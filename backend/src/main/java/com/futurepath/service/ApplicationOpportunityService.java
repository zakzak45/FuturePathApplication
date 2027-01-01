package com.futurepath.service;

import com.futurepath.dto.ApplicationOpportunityDTO;
import com.futurepath.dto.OpportunityPageDTO;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Active application search with server-side filters and ranking.
 * Closed historical cycles are excluded from active search but stay in history.
 * Institutions stay visible while at least one applicable opportunity is active.
 */
@Service
public class ApplicationOpportunityService {

    private final InstitutionRepository institutionRepository;
    private final InstitutionApplicationCycleRepository cycleRepository;
    private final Clock clock;

    public ApplicationOpportunityService(
            InstitutionRepository institutionRepository,
            InstitutionApplicationCycleRepository cycleRepository,
            Clock clock) {
        this.institutionRepository = institutionRepository;
        this.cycleRepository = cycleRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OpportunityPageDTO search(String type, String province, Integer academicYear, String intake,
                                     String status, String programme, String query, int page, int size) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<Institution> institutions = institutionRepository.findAll();
        List<Long> ids = institutions.stream().map(Institution::getId).toList();
        java.util.Map<Long, List<InstitutionApplicationCycle>> cyclesByInstitution = cycleRepository
                .findByInstitutionIdIn(ids).stream()
                .collect(Collectors.groupingBy(cycle -> cycle.getInstitution().getId()));

        List<ApplicationOpportunityDTO> rows = new ArrayList<>();
        for (Institution institution : institutions) {
            List<InstitutionApplicationCycle> cycles =
                    cyclesByInstitution.getOrDefault(institution.getId(), List.of());
            List<ApplicationOpportunityDTO> institutionRows = new ArrayList<>();
            if (cycles.isEmpty()) {
                ApplicationOpportunityDTO legacy = legacyRow(institution, now);
                if (legacy != null) {
                    institutionRows.add(legacy);
                }
            } else {
                for (InstitutionApplicationCycle cycle : cycles) {
                    String cycleStatus = ApplicationStatusService.calculate(cycle, now);
                    if (ApplicationStatusService.CLOSED.equals(cycleStatus)) {
                        continue;
                    }
                    ApplicationOpportunityDTO row = toRow(institution, cycle, cycleStatus);
                    if (row.getApplicationUrl() == null) {
                        continue;
                    }
                    institutionRows.add(row);
                }
            }
            for (ApplicationOpportunityDTO row : institutionRows) {
                if (matchesFilters(row, type, province, academicYear, intake, status, programme, query)) {
                    rows.add(row);
                }
            }
        }

        rows.sort(Comparator
                .comparingInt((ApplicationOpportunityDTO row) -> rank(row.getStatus()))
                .thenComparing(row -> rankDate(row), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ApplicationOpportunityDTO::getInstitutionName,
                        String.CASE_INSENSITIVE_ORDER));

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        long total = rows.size();
        int from = Math.min(safePage * safeSize, rows.size());
        int to = Math.min(from + safeSize, rows.size());
        OpportunityPageDTO result = new OpportunityPageDTO();
        result.setItems(new ArrayList<>(rows.subList(from, to)));
        result.setPage(safePage);
        result.setSize(safeSize);
        result.setTotal(total);
        return result;
    }

    private java.time.LocalDate rankDate(ApplicationOpportunityDTO row) {
        if (ApplicationStatusService.isActive(row.getStatus())) {
            return row.getClosingDate();
        }
        if (ApplicationStatusService.isUpcoming(row.getStatus())) {
            return row.getOpeningDate();
        }
        return row.getOpeningDate() != null ? row.getOpeningDate() : row.getClosingDate();
    }

    private boolean matchesFilters(ApplicationOpportunityDTO row, String type, String province,
                                   Integer academicYear, String intake, String status,
                                   String programme, String query) {
        if (hasText(type) && (row.getInstitutionType() == null
                || !row.getInstitutionType().equalsIgnoreCase(type.trim()))) {
            return false;
        }
        if (hasText(province) && (row.getProvince() == null
                || !row.getProvince().equalsIgnoreCase(province.trim()))) {
            return false;
        }
        if (academicYear != null && !academicYear.equals(row.getAcademicYear())) {
            return false;
        }
        if (hasText(intake) && (row.getIntake() == null
                || !row.getIntake().equalsIgnoreCase(intake.trim()))) {
            return false;
        }
        if (hasText(status) && (row.getStatus() == null
                || !row.getStatus().equalsIgnoreCase(status.trim()))) {
            return false;
        }
        if (hasText(programme)) {
            String target = programme.trim().toLowerCase(Locale.ROOT);
            boolean match = row.getProgrammeName() != null
                    && row.getProgrammeName().toLowerCase(Locale.ROOT).contains(target);
            if (!match) {
                return false;
            }
        }
        if (hasText(query)) {
            String target = query.trim().toLowerCase(Locale.ROOT);
            boolean match = (row.getInstitutionName() != null
                    && row.getInstitutionName().toLowerCase(Locale.ROOT).contains(target))
                    || (row.getInstitutionCode() != null
                    && row.getInstitutionCode().toLowerCase(Locale.ROOT).contains(target))
                    || (row.getProgrammeName() != null
                    && row.getProgrammeName().toLowerCase(Locale.ROOT).contains(target));
            if (!match) {
                return false;
            }
        }
        return true;
    }

    private ApplicationOpportunityDTO legacyRow(Institution institution, ZonedDateTime now) {
        String legacyStatus = ApplicationAvailabilityService.calculateStatus(
                institution.getApplicationOpeningDate(),
                institution.getApplicationClosingDate(),
                institution.getApplicationClosingTime(),
                institution.isApplicationDatesVerified(),
                now);
        if (ApplicationAvailabilityService.STATUS_CLOSED.equals(legacyStatus)) {
            return null;
        }
        String url = ApplicationAvailabilityService.isValidApplicationUrl(institution.getApplicationUrl())
                ? institution.getApplicationUrl()
                : ApplicationAvailabilityService.isValidApplicationUrl(institution.getOfficialAdmissionsUrl())
                        ? institution.getOfficialAdmissionsUrl() : null;
        if (url == null) {
            return null;
        }
        ApplicationOpportunityDTO dto = new ApplicationOpportunityDTO();
        dto.setInstitutionId(institution.getId());
        dto.setInstitutionName(institution.getName());
        dto.setInstitutionCode(institution.getCode());
        dto.setInstitutionType(institution.getType() == null ? null : institution.getType().name());
        dto.setProvince(institution.getProvince());
        dto.setWebsiteUrl(institution.getWebsiteUrl());
        dto.setAcademicYear(institution.getAcademicYear());
        dto.setIntake(ApplicationCycleService.INTAKE_MAIN);
        dto.setOpeningDate(institution.getApplicationOpeningDate());
        dto.setClosingDate(institution.getApplicationClosingDate());
        dto.setClosingTime(institution.getApplicationClosingTime());
        String status = institution.isApplicationDatesVerified()
                ? switch (legacyStatus) {
                    case ApplicationAvailabilityService.STATUS_OPEN ->
                            ApplicationStatusService.OPEN;
                    case ApplicationAvailabilityService.STATUS_DUE_TODAY ->
                            ApplicationStatusService.CLOSING_SOON;
                    case ApplicationAvailabilityService.STATUS_UPCOMING ->
                            ApplicationStatusService.OPENING_SOON;
                    default -> ApplicationStatusService.UNVERIFIED;
                }
                : ApplicationStatusService.UNVERIFIED;
        dto.setStatus(status);
        dto.setStatusLabel(ApplicationStatusService.label(status));
        dto.setDateClassification(institution.isApplicationDatesVerified()
                ? DateClassification.VERIFIED.name() : DateClassification.UNVERIFIED.name());
        dto.setVerificationStatus(institution.isApplicationDatesVerified()
                ? VerificationStatus.VERIFIED.name() : VerificationStatus.UNVERIFIED.name());
        dto.setApplicationUrl(url);
        dto.setSourceUrl(institution.getApplicationDatesSourceUrl());
        dto.setLastUpdated(institution.getApplicationDatesUpdatedAt());
        return dto;
    }

    private ApplicationOpportunityDTO toRow(Institution institution, InstitutionApplicationCycle cycle,
                                            String status) {
        String url = ApplicationAvailabilityService.isValidApplicationUrl(cycle.getApplicationUrl())
                ? cycle.getApplicationUrl()
                : ApplicationAvailabilityService.isValidApplicationUrl(institution.getApplicationUrl())
                        ? institution.getApplicationUrl()
                        : ApplicationAvailabilityService.isValidApplicationUrl(institution.getOfficialAdmissionsUrl())
                                ? institution.getOfficialAdmissionsUrl() : null;
        ApplicationOpportunityDTO dto = new ApplicationOpportunityDTO();
        dto.setInstitutionId(institution.getId());
        dto.setInstitutionName(institution.getName());
        dto.setInstitutionCode(institution.getCode());
        dto.setInstitutionType(institution.getType() == null ? null : institution.getType().name());
        dto.setProvince(institution.getProvince());
        dto.setWebsiteUrl(institution.getWebsiteUrl());
        dto.setCycleId(cycle.getId());
        dto.setAcademicYear(cycle.getAcademicYear());
        dto.setIntake(cycle.getIntake());
        dto.setProgrammeName(cycle.getProgrammeName());
        dto.setFaculty(cycle.getFaculty());
        dto.setCampus(cycle.getCampus());
        dto.setOpeningDate(cycle.getOpeningDate());
        dto.setClosingDate(cycle.getClosingDate());
        dto.setClosingTime(cycle.getClosingTime());
        dto.setStatus(status);
        dto.setStatusLabel(ApplicationStatusService.label(status));
        dto.setDateClassification(cycle.getDateClassification() == null
                ? null : cycle.getDateClassification().name());
        dto.setVerificationStatus(cycle.getVerificationStatus() == null
                ? null : cycle.getVerificationStatus().name());
        dto.setApplicationUrl(url);
        dto.setSourceUrl(cycle.getSourceUrl());
        dto.setLastUpdated(cycle.getLastUpdatedAt());
        return dto;
    }

    private static int rank(String status) {
        if (ApplicationStatusService.CLOSING_SOON.equals(status)) return 0;
        if (ApplicationStatusService.OPEN.equals(status)) return 1;
        if (ApplicationStatusService.OPENING_SOON.equals(status)) return 2;
        if (ApplicationStatusService.UPCOMING.equals(status)) return 3;
        if (ApplicationStatusService.EXPECTED.equals(status)) return 4;
        return 5;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
