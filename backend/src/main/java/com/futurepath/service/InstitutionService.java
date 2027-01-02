package com.futurepath.service;

import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.Institution;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InstitutionService {

    private final InstitutionRepository institutionRepository;

    @Transactional(readOnly = true)
    public List<InstitutionDTO> getInstitutionsByType(Institution.InstitutionType type) {
        return institutionRepository.findByType(type).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InstitutionDTO> getAllInstitutions() {
        return institutionRepository.findAll().stream()
                .sorted(Comparator.comparing(Institution::getName, String.CASE_INSENSITIVE_ORDER))
                .map(this::toDto)
                .toList();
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
}
