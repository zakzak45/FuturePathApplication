package com.futurepath.service;

import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.Institution;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InstitutionService {
    
    private final InstitutionRepository institutionRepository;

    @Transactional(readOnly = true)
    public List<InstitutionDTO> getInstitutionsByType(Institution.InstitutionType type) {
        return institutionRepository.findByType(type).stream()
                .map(this::convertToDTO)
                .toList();
    }
    
    private InstitutionDTO convertToDTO(Institution institution) {
        InstitutionDTO dto = new InstitutionDTO();
        dto.setId(institution.getId());
        dto.setName(institution.getName());
        dto.setType(institution.getType());
        return dto;
    }
}
