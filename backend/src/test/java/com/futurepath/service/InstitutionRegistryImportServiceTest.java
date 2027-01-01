package com.futurepath.service;

import com.futurepath.config.InstitutionRegistry;
import com.futurepath.entity.Institution;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstitutionRegistryImportServiceTest {

    @Mock
    private InstitutionRepository institutionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void importsAllTvetAndPrivateInstitutionsOnceAndPreventsDuplicates() {
        List<Institution> stored = new ArrayList<>();
        when(institutionRepository.findAll()).thenAnswer(invocation -> new ArrayList<>(stored));
        when(institutionRepository.save(any(Institution.class))).thenAnswer(invocation -> {
            Institution institution = invocation.getArgument(0);
            if (institution.getId() == null) {
                institution.setId((long) stored.size() + 1);
                stored.add(institution);
            }
            return institution;
        });

        InstitutionRegistryImportService service = new InstitutionRegistryImportService(institutionRepository);

        Map<String, Object> first = service.importRegistry();
        Map<String, Object> second = service.importRegistry();

        assertEquals(50, InstitutionRegistry.tvet().size());
        assertEquals(50, first.get("totalTvet"));
        assertEquals(50, stored.stream().filter(i -> i.getType() == Institution.InstitutionType.PUBLIC_TVET_COLLEGE).count());
        assertEquals((int) first.get("totalPrivate"),
                stored.stream().filter(i -> i.getType()
                        == Institution.InstitutionType.PRIVATE_HIGHER_EDUCATION_INSTITUTION).count());
        assertEquals(0, first.get("invalidLinks"));
        assertEquals(0, second.get("created"));
        assertEquals(stored.size(), InstitutionRegistry.all().size());
        // Second import does not create duplicates or change stored records.
        assertEquals(0, second.get("updated"));
        assertTrue((int) first.get("created") > 100);
        // TVET entries come from the DHET list and are marked registration verified.
        Institution tvet = stored.stream().filter(i -> "CJTC".equals(i.getCode())).findFirst().orElseThrow();
        assertTrue(tvet.isRegistrationVerified());
        assertEquals("Gauteng", tvet.getProvince());
        assertTrue(tvet.getWebsiteUrl().startsWith("https://"));
    }
}
