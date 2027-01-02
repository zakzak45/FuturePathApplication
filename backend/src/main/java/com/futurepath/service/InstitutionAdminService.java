package com.futurepath.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futurepath.dto.InstitutionAdminRequest;
import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionChangeHistory;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.InstitutionChangeHistoryRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InstitutionAdminService {

    private final InstitutionRepository institutionRepository;
    private final InstitutionChangeHistoryRepository historyRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional
    public InstitutionDTO create(InstitutionAdminRequest request, Long actorId) {
        validate(request);
        if (institutionRepository.findByCode(request.code().trim()).isPresent()
                || institutionRepository.findByNameIgnoreCase(request.name().trim()).isPresent()) {
            throw new IllegalArgumentException("An institution with this name or code already exists.");
        }
        Institution institution = new Institution();
        apply(institution, request);
        Institution saved = institutionRepository.save(institution);
        recordHistory(saved, actorId, "CREATED", null);
        return toDto(saved);
    }

    @Transactional
    public InstitutionDTO update(Long id, InstitutionAdminRequest request, Long actorId) {
        validate(request);
        Institution institution = institutionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Institution", "id", id));
        if (institutionRepository.findByCode(request.code().trim())
                .filter(existing -> !existing.getId().equals(id)).isPresent()
                || institutionRepository.findByNameIgnoreCase(request.name().trim())
                        .filter(existing -> !existing.getId().equals(id)).isPresent()) {
            throw new IllegalArgumentException("An institution with this name or code already exists.");
        }
        String previous = snapshot(institution);
        apply(institution, request);
        Institution saved = institutionRepository.save(institution);
        recordHistory(saved, actorId, "UPDATED", previous);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<InstitutionChangeHistory> getHistory(Long id) {
        if (!institutionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Institution", "id", id);
        }
        return historyRepository.findByInstitutionIdOrderByChangedAtDesc(id);
    }

    private void validate(InstitutionAdminRequest request) {
        validateUrl(request.websiteUrl());
        validateUrl(request.applicationUrl());
        validateUrl(request.officialAdmissionsUrl());
    }

    private void validateUrl(String value) {
        if (value == null || value.isBlank()) return;
        try {
            URI uri = URI.create(value.trim());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException("Institution links must use HTTP or HTTPS and include a host.");
            }
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().startsWith("Institution links")) {
                throw exception;
            }
            throw new IllegalArgumentException("Institution link URL is not valid.");
        }
    }

    private void apply(Institution institution, InstitutionAdminRequest request) {
        institution.setName(request.name().trim());
        institution.setCode(request.code().trim());
        institution.setType(request.type());
        institution.setWebsiteUrl(trimToNull(request.websiteUrl()));
        institution.setApplicationUrl(trimToNull(request.applicationUrl()));
        institution.setApplicationPortalName(trimToNull(request.applicationPortalName()));
        institution.setOfficialAdmissionsUrl(trimToNull(request.officialAdmissionsUrl()));
        institution.setProvince(trimToNull(request.province()));
        institution.setCity(trimToNull(request.city()));
    }

    private InstitutionDTO toDto(Institution institution) {
        InstitutionDTO dto = new InstitutionDTO();
        dto.setId(institution.getId());
        dto.setName(institution.getName());
        dto.setCode(institution.getCode());
        dto.setType(institution.getType());
        dto.setOfficialAdmissionsUrl(institution.getOfficialAdmissionsUrl());
        dto.setProvince(institution.getProvince());
        dto.setCity(institution.getCity());
        dto.setWebsiteUrl(institution.getWebsiteUrl());
        dto.setRegistrationSourceUrl(institution.getRegistrationSourceUrl());
        dto.setRegistrationVerified(institution.isRegistrationVerified());
        dto.setApplicationUrl(institution.getApplicationUrl());
        dto.setApplicationPortalName(institution.getApplicationPortalName());
        return dto;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String snapshot(Institution institution) {
        return json(new InstitutionAdminRequest(institution.getName(), institution.getCode(),
                institution.getType(), institution.getWebsiteUrl(), institution.getApplicationUrl(),
                institution.getApplicationPortalName(), institution.getOfficialAdmissionsUrl(),
                institution.getProvince(), institution.getCity()));
    }

    private void recordHistory(Institution institution, Long actorId, String changeType, String previousValues) {
        InstitutionChangeHistory history = new InstitutionChangeHistory();
        history.setInstitutionId(institution.getId());
        history.setChangedByUserId(actorId);
        history.setChangeType(changeType);
        history.setPreviousValues(previousValues);
        history.setNewValues(snapshot(institution));
        history.setChangedAt(clock.instant());
        historyRepository.save(history);
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not record institution change history.", exception);
        }
    }
}
