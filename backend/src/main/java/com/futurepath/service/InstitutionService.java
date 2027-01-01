package com.futurepath.service;

import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.ApsMarkBand;
import com.futurepath.entity.ApplicationDateSource;
import com.futurepath.entity.Institution;
import com.futurepath.repository.ApplicationDateSourceRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class InstitutionService {
    
    private final InstitutionRepository institutionRepository;
    private final ApplicationDateSourceRepository applicationDateSourceRepository;

    @Transactional(readOnly = true)
    public List<InstitutionDTO> getInstitutionsByType(Institution.InstitutionType type) {
        return institutionRepository.findByType(type).stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InstitutionDTO> getAllInstitutions() {
        return institutionRepository.findAll().stream()
                .sorted(Comparator.comparing(Institution::getName, String.CASE_INSENSITIVE_ORDER))
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional
    public InstitutionDTO saveInstitution(InstitutionDTO dto) {
        if (dto.getName() == null || dto.getName().isBlank()
                || dto.getCode() == null || dto.getCode().isBlank()
                || dto.getType() == null) {
            throw new IllegalArgumentException("Institution name, code, and type are required");
        }
        String code = dto.getCode().trim().toUpperCase(Locale.ROOT);
        String name = dto.getName().trim();
        institutionRepository.findByCode(code).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), dto.getId())) {
                throw new IllegalArgumentException("An institution with this code already exists");
            }
        });
        institutionRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), dto.getId())) {
                throw new IllegalArgumentException("An institution with this name already exists");
            }
        });

        validateApsRules(dto);
        boolean isNew = dto.getId() == null;
        Institution institution = isNew
                ? new Institution()
                : institutionRepository.findById(dto.getId())
                        .orElseThrow(() -> new IllegalArgumentException("Institution was not found"));
        List<ApsMarkBand> newBands = dto.getApsMarkBands() == null
                ? new ArrayList<>()
                : new ArrayList<>(dto.getApsMarkBands());
        boolean apsChanged = isNew
                || !Objects.equals(institution.getApsSubjectsToCount(), dto.getApsSubjectsToCount())
                || !Objects.equals(institution.getLifeOrientationCounts(), dto.getLifeOrientationCounts())
                || !Objects.equals(institution.getApsMarkBands(), newBands);
        institution.setName(name);
        institution.setCode(code);
        institution.setType(dto.getType());
        if (dto.getOfficialAdmissionsUrl() != null) {
            institution.setOfficialAdmissionsUrl(dto.getOfficialAdmissionsUrl());
        }
        institution.setProvince(trimToNull(dto.getProvince()));
        institution.setWebsiteUrl(trimToNull(dto.getWebsiteUrl()));
        institution.setRegistrationSourceUrl(trimToNull(dto.getRegistrationSourceUrl()));
        institution.setRegistrationVerified(dto.isRegistrationVerified());
        if (apsChanged) {
            institution.setApsRulesVerified(false);
        }
        institution.setApsSubjectsToCount(dto.getApsSubjectsToCount());
        institution.setLifeOrientationCounts(dto.getLifeOrientationCounts());
        institution.setApsMarkBands(newBands);
        validateApplicationWindow(dto.getApplicationOpeningDate(), dto.getApplicationClosingDate());
        boolean applicationDatesChanged = isNew
                || !Objects.equals(institution.getApplicationOpeningDate(), dto.getApplicationOpeningDate())
                || !Objects.equals(institution.getApplicationClosingDate(), dto.getApplicationClosingDate())
                || !Objects.equals(institution.getApplicationClosingTime(), dto.getApplicationClosingTime())
                || !Objects.equals(institution.getApplicationUrl(), dto.getApplicationUrl())
                || !Objects.equals(institution.getAcademicYear(), dto.getAcademicYear());
        institution.setApplicationOpeningDate(dto.getApplicationOpeningDate());
        institution.setApplicationClosingDate(dto.getApplicationClosingDate());
        institution.setApplicationClosingTime(dto.getApplicationClosingTime());
        institution.setApplicationUrl(trimToNull(dto.getApplicationUrl()));
        institution.setAcademicYear(dto.getAcademicYear());
        if (applicationDatesChanged) {
            java.time.Instant now = java.time.Instant.now();
            boolean hasDates = dto.getApplicationOpeningDate() != null || dto.getApplicationClosingDate() != null;
            institution.setApplicationDatesUpdatedAt(now);
            // A manual admin change is an authoritative override.
            institution.setApplicationDatesVerified(hasDates);
            institution.setApplicationDatesVerifiedAt(hasDates ? now : null);
            institution.setApplicationDatesSourceUrl(hasDates
                    ? trimToNull(dto.getOfficialAdmissionsUrl()) != null
                            ? trimToNull(dto.getOfficialAdmissionsUrl())
                            : trimToNull(dto.getApplicationUrl())
                    : null);
            Institution saved = institutionRepository.save(institution);
            recordAdminOverride(saved, hasDates, now);
            return convertToDTO(saved);
        }
        return convertToDTO(institutionRepository.save(institution));
    }

    private void recordAdminOverride(Institution institution, boolean hasDates, java.time.Instant now) {
        ApplicationDateSource history = new ApplicationDateSource();
        history.setInstitutionId(institution.getId());
        history.setSourceUrl(institution.getApplicationDatesSourceUrl() != null
                ? institution.getApplicationDatesSourceUrl()
                : "admin-override");
        history.setSourceType("ADMIN_OVERRIDE");
        history.setDiscoveryStatus(hasDates ? "VERIFIED" : "UNVERIFIED");
        history.setAcademicYear(institution.getAcademicYear());
        history.setOpeningDate(institution.getApplicationOpeningDate());
        history.setClosingDate(institution.getApplicationClosingDate());
        history.setClosingTime(institution.getApplicationClosingTime());
        history.setMessage(hasDates
                ? "Dates set or corrected by an administrator."
                : "Dates cleared by an administrator; shown as unverified.");
        history.setApplied(hasDates);
        history.setCheckedAt(now);
        applicationDateSourceRepository.save(history);
    }

    private void validateApplicationWindow(java.time.LocalDate opening, java.time.LocalDate closing) {
        if (opening != null && closing != null && closing.isBefore(opening)) {
            throw new IllegalArgumentException("The application closing date cannot be before the opening date");
        }
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void validateApsRules(InstitutionDTO dto) {
        // Existing APS rule validation remains unchanged.
        List<ApsMarkBand> bands = dto.getApsMarkBands() == null
                ? List.of()
                : dto.getApsMarkBands().stream()
                        .sorted(Comparator.comparing(ApsMarkBand::getMinimumMark,
                                Comparator.nullsFirst(Integer::compareTo)))
                        .toList();
        boolean hasAnyRule = !bands.isEmpty() || dto.getApsSubjectsToCount() != null
                || dto.getLifeOrientationCounts() != null;
        if (hasAnyRule && (bands.isEmpty() || dto.getApsSubjectsToCount() == null
                || dto.getApsSubjectsToCount() < 1 || dto.getLifeOrientationCounts() == null)) {
            throw new IllegalArgumentException("Complete all APS settings or leave them empty");
        }
        for (int i = 0; i < bands.size(); i++) {
            var band = bands.get(i);
            if (band.getMinimumMark() == null || band.getMaximumMark() == null || band.getPoints() == null
                    || band.getMinimumMark() < 0 || band.getMaximumMark() > 100
                    || band.getMinimumMark() > band.getMaximumMark() || band.getPoints() < 0) {
                throw new IllegalArgumentException("APS bands need valid mark ranges from 0 to 100 and non-negative points");
            }
            if (i > 0 && bands.get(i - 1).getMaximumMark() >= band.getMinimumMark()) {
                throw new IllegalArgumentException("APS mark bands must not overlap");
            }
            if (i > 0 && bands.get(i - 1).getMaximumMark() + 1 != band.getMinimumMark()) {
                throw new IllegalArgumentException("APS mark bands must cover each mark without gaps");
            }
        }
        if (!bands.isEmpty()
                && (bands.get(0).getMinimumMark() != 0 || bands.get(bands.size() - 1).getMaximumMark() != 100)) {
            throw new IllegalArgumentException("APS mark bands must cover marks from 0 to 100");
        }
    }
    
    private InstitutionDTO convertToDTO(Institution institution) {
        InstitutionDTO dto = new InstitutionDTO();
        dto.setId(institution.getId());
        dto.setName(institution.getName());
        dto.setCode(institution.getCode());
        dto.setType(institution.getType());
        dto.setOfficialAdmissionsUrl(institution.getOfficialAdmissionsUrl());
        dto.setProvince(institution.getProvince());
        dto.setWebsiteUrl(institution.getWebsiteUrl());
        dto.setRegistrationSourceUrl(institution.getRegistrationSourceUrl());
        dto.setRegistrationVerified(institution.isRegistrationVerified());
        dto.setApsRulesVerified(institution.isApsRulesVerified());
        dto.setAdmissionsSourceCheckedAt(institution.getAdmissionsSourceCheckedAt());
        dto.setAdmissionsSourceStatus(institution.getAdmissionsSourceStatus());
        dto.setAdmissionsSourceMessage(institution.getAdmissionsSourceMessage());
        dto.setApsSubjectsToCount(institution.getApsSubjectsToCount());
        dto.setLifeOrientationCounts(institution.getLifeOrientationCounts());
        // Copy the lazy collection inside the transaction so JSON serialization never
        // touches an uninitialized Hibernate proxy (that caused HTTP 500 on GET /api/institutions).
        dto.setApsMarkBands(institution.getApsMarkBands() == null
                ? new ArrayList<>()
                : new ArrayList<>(institution.getApsMarkBands()));
        dto.setApplicationUrl(institution.getApplicationUrl());
        dto.setApplicationOpeningDate(institution.getApplicationOpeningDate());
        dto.setApplicationClosingDate(institution.getApplicationClosingDate());
        dto.setApplicationClosingTime(institution.getApplicationClosingTime());
        dto.setAcademicYear(institution.getAcademicYear());
        dto.setApplicationDatesUpdatedAt(institution.getApplicationDatesUpdatedAt());
        dto.setApplicationDatesVerified(institution.isApplicationDatesVerified());
        dto.setApplicationDatesSourceUrl(institution.getApplicationDatesSourceUrl());
        dto.setApplicationDatesVerifiedAt(institution.getApplicationDatesVerifiedAt());
        return dto;
    }
}
