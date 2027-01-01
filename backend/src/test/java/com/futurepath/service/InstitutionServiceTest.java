package com.futurepath.service;

import com.futurepath.entity.Institution;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstitutionServiceTest {

    @Test
    void retainsGeneralInstitutionDetailsAndApplicationLinksInReadOnlyLookup() {
        Institution institution = new Institution();
        institution.setId(1L);
        institution.setName("Future University");
        institution.setCode("FU");
        institution.setType(Institution.InstitutionType.UNIVERSITY);
        institution.setOfficialAdmissionsUrl("https://example.test/admissions");
        institution.setProvince("Gauteng");
        institution.setWebsiteUrl("https://example.test");
        institution.setRegistrationSourceUrl("https://example.test/registry");
        institution.setRegistrationVerified(true);
        institution.setApplicationUrl("https://example.test/apply");

        InstitutionRepository repository = mock(InstitutionRepository.class);
        when(repository.findAll()).thenReturn(List.of(institution));

        var result = new InstitutionService(repository).getAllInstitutions().getFirst();

        assertEquals("Gauteng", result.getProvince());
        assertEquals("https://example.test", result.getWebsiteUrl());
        assertEquals("https://example.test/registry", result.getRegistrationSourceUrl());
        assertEquals("https://example.test/admissions", result.getOfficialAdmissionsUrl());
        assertEquals("https://example.test/apply", result.getApplicationUrl());
        assertEquals(true, result.isRegistrationVerified());
    }
}
