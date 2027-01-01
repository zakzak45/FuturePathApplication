package com.futurepath.controller;

import com.futurepath.dto.ApplicationCycleDTO;
import com.futurepath.dto.ApplicationCycleRequest;
import com.futurepath.dto.AdmissionsCalendarEntryRequest;
import com.futurepath.entity.ApplicationDateHistory;
import com.futurepath.entity.ApplicationDateSource;
import com.futurepath.entity.ApplicationVerificationLog;
import com.futurepath.entity.Institution;
import com.futurepath.repository.ApplicationDateHistoryRepository;
import com.futurepath.repository.ApplicationDateSourceRepository;
import com.futurepath.repository.ApplicationVerificationLogRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.ApplicationAvailabilityService;
import com.futurepath.service.ApplicationCycleService;
import com.futurepath.service.ApplicationDateDiscoveryService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * Admin visibility and management for application cycles: discovery results,
 * verification status, source history, failures, manual re-check, and cycle
 * create / verify / correct / unverify actions with audit history.
 */
@RestController
@RequestMapping("/api/admin/admissions")
@RequiredArgsConstructor
public class AdminAdmissionsController {

    private final InstitutionRepository institutionRepository;
    private final ApplicationDateSourceRepository historyRepository;
    private final ApplicationDateHistoryRepository dateHistoryRepository;
    private final ApplicationVerificationLogRepository verificationLogRepository;
    private final ApplicationDateDiscoveryService discoveryService;
    private final ApplicationCycleService cycleService;
    private final Clock clock;

    @GetMapping("/opportunities")
    public ResponseEntity<List<OpportunityDTO>> getOpportunities() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<OpportunityDTO> rows = institutionRepository.findAll().stream()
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
    public ResponseEntity<Map<String, Integer>> triggerSync(
            @RequestParam(required = false) Integer academicYear) {
        ApplicationDateDiscoveryService.DiscoverySummary summary = academicYear == null
                ? discoveryService.discoverNow() : discoveryService.discoverNow(academicYear);
        return ResponseEntity.ok(Map.of(
                "checked", summary.checked(),
                "updated", summary.updated(),
                "unverified", summary.unverified(),
                "failed", summary.failed()));
    }

    @PostMapping("/calendar/2027/import")
    public ResponseEntity<Map<String, Object>> import2027Calendar(
            @RequestBody List<AdmissionsCalendarEntryRequest> entries) {
        return ResponseEntity.ok(cycleService.importExpectedCalendar(2027, entries));
    }

    // ------------------------------------------------------------ cycle management

    @GetMapping("/cycles")
    public ResponseEntity<List<ApplicationCycleDTO>> getCycles(@RequestParam Long institutionId) {
        return ResponseEntity.ok(cycleService.listByInstitution(institutionId));
    }

    @PostMapping("/institutions/{institutionId}/cycles")
    public ResponseEntity<ApplicationCycleDTO> createCycle(
            @PathVariable Long institutionId,
            @RequestBody ApplicationCycleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(cycleService.create(institutionId, request, actorId(actor)));
    }

    @PutMapping("/cycles/{id}")
    public ResponseEntity<ApplicationCycleDTO> updateCycle(
            @PathVariable Long id,
            @RequestBody ApplicationCycleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(cycleService.update(id, request, actorId(actor)));
    }

    @PostMapping("/cycles/{id}/verify")
    public ResponseEntity<ApplicationCycleDTO> verifyCycle(
            @PathVariable Long id,
            @RequestBody(required = false) ApplicationCycleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(cycleService.verify(id, request, actorId(actor)));
    }

    @PostMapping("/cycles/{id}/correct")
    public ResponseEntity<ApplicationCycleDTO> correctCycle(
            @PathVariable Long id,
            @RequestBody ApplicationCycleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(cycleService.correct(id, request, actorId(actor)));
    }

    @PostMapping("/cycles/{id}/unverify")
    public ResponseEntity<ApplicationCycleDTO> unverifyCycle(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(cycleService.unverify(id, body == null ? null : body.get("reason"),
                actorId(actor)));
    }

    @GetMapping("/cycles/{id}/history")
    public ResponseEntity<List<DateHistoryDTO>> getCycleHistory(@PathVariable Long id) {
        return ResponseEntity.ok(dateHistoryRepository.findByCycleIdOrderByChangedAtDesc(id).stream()
                .map(this::toDateHistoryDto).toList());
    }

    @GetMapping("/verification-log")
    public ResponseEntity<List<VerificationLogDTO>> getVerificationLog(
            @RequestParam(required = false) Long institutionId) {
        List<ApplicationVerificationLog> rows = institutionId == null
                ? verificationLogRepository.findTop100ByOrderByStartedAtDesc()
                : verificationLogRepository.findTop100ByInstitutionIdOrderByStartedAtDesc(institutionId);
        return ResponseEntity.ok(rows.stream().map(this::toVerificationLogDto).toList());
    }

    private Long actorId(AuthenticatedUser actor) {
        return actor == null ? null : actor.userId();
    }

    private DateHistoryDTO toDateHistoryDto(ApplicationDateHistory history) {
        DateHistoryDTO dto = new DateHistoryDTO();
        dto.setId(history.getId());
        dto.setCycleId(history.getCycleId());
        dto.setInstitutionId(history.getInstitutionId());
        dto.setChangedByUserId(history.getChangedByUserId());
        dto.setPreviousOpeningDate(history.getPreviousOpeningDate());
        dto.setPreviousClosingDate(history.getPreviousClosingDate());
        dto.setPreviousClosingTime(history.getPreviousClosingTime());
        dto.setPreviousClassification(history.getPreviousClassification());
        dto.setPreviousVerificationStatus(history.getPreviousVerificationStatus());
        dto.setNewOpeningDate(history.getNewOpeningDate());
        dto.setNewClosingDate(history.getNewClosingDate());
        dto.setNewClosingTime(history.getNewClosingTime());
        dto.setNewClassification(history.getNewClassification());
        dto.setNewVerificationStatus(history.getNewVerificationStatus());
        dto.setReason(history.getReason());
        dto.setChangedAt(history.getChangedAt());
        return dto;
    }

    private VerificationLogDTO toVerificationLogDto(ApplicationVerificationLog log) {
        VerificationLogDTO dto = new VerificationLogDTO();
        dto.setId(log.getId());
        dto.setRunId(log.getRunId());
        dto.setInstitutionId(log.getInstitutionId());
        dto.setInstitutionName(log.getInstitutionId() == null ? null
                : institutionRepository.findById(log.getInstitutionId()).map(Institution::getName).orElse("Unknown"));
        dto.setCycleId(log.getCycleId());
        dto.setSourceUrl(log.getSourceUrl());
        dto.setOutcome(log.getOutcome());
        dto.setMessage(log.getMessage());
        dto.setStartedAt(log.getStartedAt());
        dto.setFinishedAt(log.getFinishedAt());
        return dto;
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
        dto.setType(institution.getType() == null ? null : institution.getType().name());
        dto.setProvince(institution.getProvince());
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
        private String type;
        private String province;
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

    @Data
    public static class DateHistoryDTO {
        private Long id;
        private Long cycleId;
        private Long institutionId;
        private Long changedByUserId;
        private java.time.LocalDate previousOpeningDate;
        private java.time.LocalDate previousClosingDate;
        private java.time.LocalTime previousClosingTime;
        private String previousClassification;
        private String previousVerificationStatus;
        private java.time.LocalDate newOpeningDate;
        private java.time.LocalDate newClosingDate;
        private java.time.LocalTime newClosingTime;
        private String newClassification;
        private String newVerificationStatus;
        private String reason;
        private Instant changedAt;
    }

    @Data
    public static class VerificationLogDTO {
        private Long id;
        private String runId;
        private Long institutionId;
        private String institutionName;
        private Long cycleId;
        private String sourceUrl;
        private String outcome;
        private String message;
        private Instant startedAt;
        private Instant finishedAt;
    }
}
