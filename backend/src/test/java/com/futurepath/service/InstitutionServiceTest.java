package com.futurepath.service;

import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.ApsMarkBand;
import com.futurepath.entity.Institution;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstitutionServiceTest {
    @Mock
    private InstitutionRepository institutionRepository;

    @Mock
    private com.futurepath.repository.ApplicationDateSourceRepository applicationDateSourceRepository;

    @InjectMocks
    private InstitutionService service;

    @Test
    void savesInstitutionSpecificScoringRules() {
        when(institutionRepository.findByCode("UJ")).thenReturn(Optional.empty());
        when(institutionRepository.save(any(Institution.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        InstitutionDTO dto = new InstitutionDTO();
        dto.setName("University of Johannesburg");
        dto.setCode("UJ");
        dto.setType(Institution.InstitutionType.UNIVERSITY);
        dto.setApsSubjectsToCount(6);
        dto.setLifeOrientationCounts(false);
        dto.setApsMarkBands(List.of(
                new ApsMarkBand(0, 49, 1),
                new ApsMarkBand(50, 100, 2)));

        InstitutionDTO saved = service.saveInstitution(dto);

        assertEquals(6, saved.getApsSubjectsToCount());
        assertEquals(2, saved.getApsMarkBands().size());
        assertFalse(saved.isApsRulesVerified());
        verify(institutionRepository).save(any(Institution.class));
    }

    @Test
    void rejectsIncompleteOrGappedScoringRules() {
        InstitutionDTO incomplete = new InstitutionDTO();
        incomplete.setName("Test University");
        incomplete.setCode("TEST");
        incomplete.setType(Institution.InstitutionType.UNIVERSITY);
        incomplete.setApsSubjectsToCount(6);

        assertThrows(IllegalArgumentException.class, () -> service.saveInstitution(incomplete));
        verify(institutionRepository, never()).save(any(Institution.class));

        InstitutionDTO gapped = new InstitutionDTO();
        gapped.setName("Test University");
        gapped.setCode("TEST");
        gapped.setType(Institution.InstitutionType.UNIVERSITY);
        gapped.setApsSubjectsToCount(6);
        gapped.setLifeOrientationCounts(false);
        gapped.setApsMarkBands(List.of(
                new ApsMarkBand(0, 40, 1),
                new ApsMarkBand(50, 100, 2)));

        assertThrows(IllegalArgumentException.class, () -> service.saveInstitution(gapped));
        verify(institutionRepository, never()).save(any(Institution.class));
    }
}
