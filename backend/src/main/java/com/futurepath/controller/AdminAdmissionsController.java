package com.futurepath.controller;

import com.futurepath.entity.ApplicationDateSource;
import com.futurepath.entity.Institution;
import com.futurepath.repository.ApplicationDateSourceRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.service.ApplicationAvailabilityService;
import com.futurepath.service.ApplicationDateDiscoveryService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * Admin visibility for automated application-date discovery: discovered
 * opportunities, verification status, source history, failures, and a manual
 * re-check trigger. Routine date entry is no longer the primary mechanism, but
 * admins can still override dates through PUT /api/institutions/{id}.
 */
@RestController
@RequestMapping("/api/admin/admissions")
@RequiredArgsConstructor
public class AdminAdmissionsController {

    private final InstitutionRepository institutionRepository;
    private final ApplicationDateSourceRepository historyRepository;
    private final ApplicationDateDiscoveryService discoveryService;
    private final Clock clock;

    @GetMapping("/opportunities")
    public ResponseEntity<List<OpportunityDTO>> getOpportunities() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<OpportunityDTO> rows = institutionRepository.findAll().stream()
                .filter(institution -> institution.getType() == Institution.InstitutionType.UNIVERSITY)
                .map(institution -> toDto(institution, now))
                .sorted(java.util.Comparator.comparing(OpportunityDTO::getName,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/history")
    public ResponseEntity<List<HistoryDTO>> getHistory(
            @RequestParam(required = false) Long institutionId) {
        List<ApplicationDateSource> rows = institutionId == null
                ? historyRepository.findTop50ByOrderByCheckedAtDesc()
                : historyRepository.findTop50ByInstitutionIdOrderByCheckedAtDesc(institutionId);
        return ResponseEntity.ok(rows.stream().map(this::toHistoryDto).toList());
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, Integer>> triggerSync() {
        ApplicationDateDiscoveryService.DiscoverySummary summary = discoveryService.discoverNow();
        return ResponseEntity.ok(Map.of(
                "checked", summary.checked(),
                "updated", summary.updated(),
                "unverified", summary.unverified(),
                "failed", summary.failed()));
    }

    private OpportunityDTO toDto(Institution institution, ZonedDateTime now) {
        String status = ApplicationAvailabilityService.calculateStatus(
                institution.getApplicationOpeningDate(),
                institution.getApplicationClosingDate(),
                institution.getApplicationClosingTime(),
                institution.isApplicationDatesVerified(),
                now);
        OpportunityDTO dto = new OpportunityDTO();
        dto.setId(institution.getId());
        dto.setName(institution.getName());
        dto.setCode(institution.getCode());
        dto.setStatus(status);
        dto.setAcademicYear(institution.getAcademicYear());
        dto.setApplicationOpeningDate(institution.getApplicationOpeningDate());
        dto.setApplicationClosingDate(institution.getApplicationClosingDate());
        dto.setApplicationClosingTime(institution.getApplicationClosingTime());
        dto.setApplicationUrl(institution.getApplicationUrl());
        dto.setApplicationDatesVerified(institution.isApplicationDatesVerified());
        dto.setApplicationDatesSourceUrl(institution.getApplicationDatesSourceUrl());
        dto.setApplicationDatesVerifiedAt(institution.getApplicationDatesVerifiedAt());
        dto.setDatesUpdatedAt(institution.getApplicationDatesUpdatedAt());
        dto.setSourceStatus(institution.getAdmissionsSourceStatus());
        dto.setSourceMessage(institution.getAdmissionsSourceMessage());
        dto.setSourceCheckedAt(institution.getAdmissionsSourceCheckedAt());
        dto.setOfficialAdmissionsUrl(institution.getOfficialAdmissionsUrl());
        return dto;
    }

    private HistoryDTO toHistoryDto(ApplicationDateSource history) {
        HistoryDTO dto = new HistoryDTO();
        dto.setId(history.getId());
        dto.setInstitutionId(history.getInstitutionId());
        dto.setInstitutionName(institutionRepository.findById(history.getInstitutionId())
                .map(Institution::getName).orElse("Unknown institution"));
        dto.setSourceUrl(history.getSourceUrl());
        dto.setSourceType(history.getSourceType());
        dto.setDiscoveryStatus(history.getDiscoveryStatus());
        dto.setAcademicYear(history.getAcademicYear());
        dto.setOpeningDate(history.getOpeningDate());
        dto.setClosingDate(history.getClosingDate());
        dto.setMessage(history.getMessage());
        dto.setApplied(history.isApplied());
        dto.setCheckedAt(history.getCheckedAt());
        return dto;
    }

    @Data
    public static class OpportunityDTO {
        private Long id;
        private String name;
        private String code;
        private String status;
        private Integer academicYear;
        private java.time.LocalDate applicationOpeningDate;
        private java.time.LocalDate applicationClosingDate;
        private java.time.LocalTime applicationClosingTime;
        private String applicationUrl;
        private boolean applicationDatesVerified;
        private String applicationDatesSourceUrl;
        private Instant applicationDatesVerifiedAt;
        private Instant datesUpdatedAt;
        private String sourceStatus;
        private String sourceMessage;
        private Instant sourceCheckedAt;
        private String officialAdmissionsUrl;
    }

    @Data
    public static class HistoryDTO {
        private Long id;
        private Long institutionId;
        private String institutionName;
        private String sourceUrl;
        private String sourceType;
        private String discoveryStatus;
        private Integer academicYear;
        private java.time.LocalDate openingDate;
        private java.time.LocalDate closingDate;
        private String message;
        private boolean applied;
        private Instant checkedAt;
    }
}
