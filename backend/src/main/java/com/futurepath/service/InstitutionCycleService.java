package com.futurepath.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futurepath.dto.InstitutionCycleDTO;
import com.futurepath.dto.InstitutionCycleRequest;
import com.futurepath.dto.NsfasDirectoryDTO;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycleHistory;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.InstitutionApplicationCycleHistoryRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class InstitutionCycleService {

    private final InstitutionApplicationCycleRepository cycleRepository;
    private final InstitutionApplicationCycleHistoryRepository historyRepository;
    private final InstitutionRepository institutionRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<InstitutionCycleDTO> getInstitutionCycles(Long institutionId) {
        return toDtos(cycleRepository.findByInstitutionIdAndArchivedFalse(institutionId));
    }

    @Transactional(readOnly = true)
    public List<InstitutionCycleDTO> getNsfasCycles() {
        return toDtos(cycleRepository.findByArchivedFalseAndOwnerTypeOrderByOpeningDateAsc(
                InstitutionApplicationCycle.OwnerType.NSFAS));
    }

    @Transactional(readOnly = true)
    public NsfasDirectoryDTO getNsfasDirectory() {
        return new NsfasDirectoryDTO("https://www.nsfas.org.za/",
                "https://my.nsfas.org.za/Application/selfservice.jsp",
                "Check the official NSFAS site for eligibility, supporting documents and current application guidance.",
                getNsfasCycles());
    }

    @Transactional(readOnly = true)
    public List<InstitutionCycleDTO> getAdminCycles(boolean archived) {
        List<InstitutionApplicationCycle> cycles = cycleRepository.findAll();
        Set<String> officialScopes = cycles.stream().filter(cycle -> !cycle.isArchived())
                .filter(cycle -> cycle.getApplicationYear() == LocalDate.now(clock).getYear())
                .map(this::scope).collect(java.util.stream.Collectors.toSet());
        return cycles.stream()
                .filter(cycle -> cycle.isArchived() == archived)
                .map(cycle -> toDto(cycle, !archived && isExpected(cycle, officialScopes)))
                .sorted(Comparator.comparing(InstitutionCycleDTO::applicationYear).reversed()
                        .thenComparing(InstitutionCycleDTO::cycleName))
                .toList();
    }

    @Transactional
    public InstitutionCycleDTO create(InstitutionCycleRequest request, Long actorId) {
        validate(request);
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        apply(cycle, request);
        cycle.setArchived(false);
        if (cycleRepository.findFirstByOwnerKeyAndApplicationYearAndIntakeYearAndCycleTypeAndArchivedFalse(
                cycle.getOwnerKey(), cycle.getApplicationYear(), cycle.getIntakeYear(), cycle.getCycleType()).isPresent()) {
            throw new IllegalArgumentException("An active cycle with this owner, year, intake, and type already exists.");
        }
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, actorId, "CREATED", null);
        return toDto(saved, isExpected(saved));
    }

    @Transactional
    public InstitutionCycleDTO update(Long id, InstitutionCycleRequest request, Long actorId) {
        InstitutionApplicationCycle cycle = cycleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application cycle", "id", id));
        if (cycle.isArchived()) {
            throw new IllegalArgumentException("Archived cycles cannot be edited.");
        }
        validate(request);
        String previous = snapshot(cycle);
        apply(cycle, request);
        if (cycleRepository.findFirstByOwnerKeyAndApplicationYearAndIntakeYearAndCycleTypeAndArchivedFalse(
                cycle.getOwnerKey(), cycle.getApplicationYear(), cycle.getIntakeYear(), cycle.getCycleType())
                .filter(existing -> !existing.getId().equals(id)).isPresent()) {
            throw new IllegalArgumentException("An active cycle with this owner, year, intake, and type already exists.");
        }
        InstitutionApplicationCycle saved = cycleRepository.save(cycle);
        recordHistory(saved, actorId, "UPDATED", previous);
        return toDto(saved, isExpected(saved));
    }

    @Transactional
    public void archive(Long id, Long actorId) {
        InstitutionApplicationCycle cycle = cycleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application cycle", "id", id));
        if (!cycle.isArchived()) {
            String previous = snapshot(cycle);
            cycle.setArchived(true);
            InstitutionApplicationCycle saved = cycleRepository.save(cycle);
            recordHistory(saved, actorId, "ARCHIVED", previous);
        }
    }

    @Transactional(readOnly = true)
    public List<InstitutionApplicationCycleHistory> getHistory(Long id) {
        if (!cycleRepository.existsById(id)) {
            throw new ResourceNotFoundException("Application cycle", "id", id);
        }
        return historyRepository.findByCycleIdOrderByChangedAtDesc(id);
    }

    private void validate(InstitutionCycleRequest request) {
        if (request.ownerType() == null) {
            throw new IllegalArgumentException("Cycle owner type is required.");
        }
        if (request.applicationYear() < 2000 || request.applicationYear() > 2200
                || request.intakeYear() < 2000 || request.intakeYear() > 2200) {
            throw new IllegalArgumentException("Application and intake years must be between 2000 and 2200.");
        }
        if ((request.openingDate() == null) != (request.closingDate() == null)) {
            throw new IllegalArgumentException("Provide both opening and closing dates, or leave both unannounced.");
        }
        if (request.openingDate() != null && request.closingDate().isBefore(request.openingDate())) {
            throw new IllegalArgumentException("Closing date cannot be before opening date.");
        }
        if (request.openingDate() != null && (request.officialSourceUrl() == null
                || request.officialSourceUrl().isBlank() || request.lastVerifiedAt() == null)) {
            throw new IllegalArgumentException("Dated cycles require an official source URL and verification date.");
        }
        validateUrl(request.officialSourceUrl(), "Official source");
        validateReminderIntervals(request.reminderDaysBefore());
        if (request.ownerType() == InstitutionApplicationCycle.OwnerType.NSFAS) {
            if (request.institutionId() != null || request.cycleType() != InstitutionApplicationCycle.CycleType.NSFAS) {
                throw new IllegalArgumentException("NSFAS cycles must use the NSFAS owner and cycle type.");
            }
        } else {
            if (request.institutionId() == null) {
                throw new IllegalArgumentException("Select an institution for this cycle.");
            }
            if (request.cycleType() == InstitutionApplicationCycle.CycleType.NSFAS) {
                throw new IllegalArgumentException("NSFAS cycle type is reserved for NSFAS cycles.");
            }
            Institution institution = institutionRepository.findById(request.institutionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Institution", "id", request.institutionId()));
            if (!isPublicInstitution(institution.getType())) {
                throw new IllegalArgumentException("Application cycles can only be added to public institutions.");
            }
        }
    }

    private void validateReminderIntervals(String value) {
        if (value == null || value.isBlank()) return;
        try {
            List<Integer> intervals = Arrays.stream(value.split(","))
                    .map(String::trim)
                    .map(Integer::parseInt)
                    .toList();
            if (intervals.size() > 8 || intervals.stream().anyMatch(days -> days < 1 || days > 365)
                    || intervals.stream().distinct().count() != intervals.size()) {
                throw new IllegalArgumentException("Reminder intervals must be distinct values from 1 to 365 days.");
            }
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Reminder intervals must be comma-separated whole numbers.");
        }
    }

    private void validateUrl(String value, String label) {
        if (value == null || value.isBlank()) return;
        try {
            URI uri = URI.create(value.trim());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException(label + " URL must use HTTP or HTTPS and include a host.");
            }
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().startsWith(label)) throw exception;
            throw new IllegalArgumentException(label + " URL is not valid.");
        }
    }

    private void apply(InstitutionApplicationCycle cycle, InstitutionCycleRequest request) {
        cycle.setOwnerType(request.ownerType());
        cycle.setInstitution(request.ownerType() == InstitutionApplicationCycle.OwnerType.INSTITUTION
                ? institutionRepository.findById(request.institutionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Institution", "id", request.institutionId()))
                : null);
        cycle.setOwnerKey(request.ownerType() == InstitutionApplicationCycle.OwnerType.NSFAS
                ? "NSFAS" : "INSTITUTION:" + request.institutionId());
        cycle.setApplicationYear(request.applicationYear());
        cycle.setIntakeYear(request.intakeYear());
        cycle.setCycleType(request.cycleType());
        cycle.setCycleName(request.cycleName().trim());
        cycle.setOpeningDate(request.openingDate());
        cycle.setClosingDate(request.closingDate());
        cycle.setOfficialSourceUrl(trimToNull(request.officialSourceUrl()));
        cycle.setLastVerifiedAt(request.lastVerifiedAt());
        cycle.setReminderDaysBefore(request.reminderDaysBefore() == null || request.reminderDaysBefore().isBlank()
                ? "14,7,3" : request.reminderDaysBefore().trim());
    }

    private List<InstitutionCycleDTO> toDtos(List<InstitutionApplicationCycle> cycles) {
        Set<String> officialScopes = cycleRepository.findByArchivedFalseAndApplicationYear(LocalDate.now(clock).getYear())
                .stream().map(this::scope).collect(java.util.stream.Collectors.toSet());
        return cycles.stream()
                .map(cycle -> toDto(cycle, isExpected(cycle, officialScopes)))
                .sorted(cycleOrder())
                .toList();
    }

    private boolean isExpected(InstitutionApplicationCycle cycle, Set<String> officialScopes) {
        return cycle.getApplicationYear() == LocalDate.now(clock).getYear() - 1
                && cycle.getOpeningDate() != null && !officialScopes.contains(scope(cycle));
    }

    private String scope(InstitutionApplicationCycle cycle) {
        return cycle.getOwnerKey() + ":" + cycle.getCycleType();
    }

    private boolean isExpected(InstitutionApplicationCycle cycle) {
        Set<String> officialScopes = cycleRepository
                .findByArchivedFalseAndApplicationYear(LocalDate.now(clock).getYear())
                .stream().map(this::scope).collect(java.util.stream.Collectors.toSet());
        return isExpected(cycle, officialScopes);
    }

    public InstitutionCycleDTO toDto(InstitutionApplicationCycle cycle, boolean expected) {
        LocalDate opening = cycle.getOpeningDate();
        LocalDate closing = cycle.getClosingDate();
        if (expected) {
            opening = projectDate(opening);
            closing = projectDate(closing);
        }

        String status = calculateStatus(opening, closing, expected, LocalDate.now(clock));
        List<Integer> reminders = Arrays.stream(cycle.getReminderDaysBefore().split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(Integer::parseInt)
                .toList();
        return new InstitutionCycleDTO(cycle.getId(), cycle.getOwnerType(),
                cycle.getInstitution() == null ? null : cycle.getInstitution().getId(),
                cycle.getInstitution() == null ? "NSFAS" : cycle.getInstitution().getName(),
                cycle.getApplicationYear(), cycle.getIntakeYear(), cycle.getCycleType(),
                cycle.getCycleName(), cycle.getOpeningDate(), cycle.getClosingDate(), cycle.getLastVerifiedAt(),
                cycle.getOfficialSourceUrl(), expected,
                expected ? LocalDate.now(clock).getYear() : cycle.getApplicationYear(),
                opening, closing, status, reminders, cycle.isArchived());
    }

    private LocalDate projectDate(LocalDate date) {
        if (date == null) return null;
        try {
            return date.withYear(LocalDate.now(clock).getYear());
        } catch (java.time.DateTimeException exception) {
            return null;
        }
    }

    private boolean isPublicInstitution(Institution.InstitutionType type) {
        return switch (type) {
            case UNIVERSITY, TRADITIONAL_UNIVERSITY, COMPREHENSIVE_UNIVERSITY,
                    UNIVERSITY_OF_TECHNOLOGY, PUBLIC_TVET_COLLEGE,
                    OTHER_PUBLIC_TERTIARY_INSTITUTION -> true;
            default -> false;
        };
    }

    public String calculateStatus(LocalDate opening, LocalDate closing, boolean expected, LocalDate today) {
        if (opening == null || closing == null) return "DATES_NOT_ANNOUNCED";
        String prefix = expected ? "EXPECTED_" : "";
        if (today.isBefore(opening)) {
            return prefix + (opening.isAfter(today.plusDays(14)) ? "UPCOMING" : "OPENING_SOON");
        }
        if (!today.isAfter(closing)) return prefix + "OPEN";
        return prefix + "CLOSED";
    }

    public Comparator<InstitutionCycleDTO> cycleOrder() {
        return Comparator.comparingInt((InstitutionCycleDTO cycle) -> statusPriority(cycle.status()))
                .thenComparing(InstitutionCycleDTO::expected)
                .thenComparing(InstitutionCycleDTO::applicationYear, Comparator.reverseOrder())
                .thenComparing(InstitutionCycleDTO::displayOpeningDate,
                        Comparator.nullsLast(Comparator.naturalOrder()));
    }

    private int statusPriority(String status) {
        if (status.endsWith("OPEN")) return 0;
        if (status.endsWith("OPENING_SOON")) return 1;
        if (status.endsWith("UPCOMING")) return 2;
        if (status.endsWith("CLOSED")) return 3;
        return 4;
    }

    private String snapshot(InstitutionApplicationCycle cycle) {
        try {
            return objectMapper.writeValueAsString(new InstitutionCycleRequest(
                    cycle.getOwnerType(),
                    cycle.getInstitution() == null ? null : cycle.getInstitution().getId(),
                    cycle.getApplicationYear(), cycle.getIntakeYear(), cycle.getCycleType(), cycle.getCycleName(),
                    cycle.getOpeningDate(), cycle.getClosingDate(), cycle.getOfficialSourceUrl(),
                    cycle.getLastVerifiedAt(), cycle.getReminderDaysBefore()));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not record application cycle history.", exception);
        }
    }

    private void recordHistory(
            InstitutionApplicationCycle cycle, Long actorId, String changeType, String previousValues) {
        InstitutionApplicationCycleHistory history = new InstitutionApplicationCycleHistory();
        history.setCycleId(cycle.getId());
        history.setChangedByUserId(actorId);
        history.setChangeType(changeType);
        history.setPreviousValues(previousValues);
        history.setNewValues(snapshot(cycle));
        history.setChangedAt(clock.instant());
        historyRepository.save(history);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
