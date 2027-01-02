package com.futurepath.service;

import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class InstitutionDirectoryServiceTest {

    @Autowired
    private InstitutionDirectoryService directoryService;

    @Autowired
    private InstitutionRepository institutionRepository;

    @Autowired
    private InstitutionApplicationCycleRepository cycleRepository;

    @Autowired
    private Clock clock;

    @Test
    @Transactional
    void searchesExactPartialAbbreviationAndTypoMatchesWithExactMatchFirst() {
        Institution exact = saveInstitution(
                "University of Cypress Valley", "CVU", Institution.InstitutionType.UNIVERSITY,
                "Gauteng", "Johannesburg");
        saveInstitution("Cypress Valley University", "CVU-ALT", Institution.InstitutionType.UNIVERSITY,
                "Gauteng", "Johannesburg");

        var exactResults = directoryService.search(
                "uNIVERSITY of cYpress VALLEY", null, null, null, null, 0, 12);
        var partialResults = directoryService.search("Cypress Val", null, null, null, null, 0, 12);
        var abbreviationResults = directoryService.search("CVU", null, null, null, null, 0, 12);
        var typoResults = directoryService.search("Cypresx Valley", null, null, null, null, 0, 12);

        assertEquals(exact.getId(), exactResults.content().getFirst().id());
        assertTrue(partialResults.content().stream().anyMatch(entry -> entry.id().equals(exact.getId())));
        assertEquals(exact.getId(), abbreviationResults.content().getFirst().id());
        assertTrue(typoResults.content().stream().anyMatch(entry -> entry.id().equals(exact.getId())));
    }

    @Test
    @Transactional
    void combinesCategoryProvinceStatusAndIntakeFiltersBeforePaginating() {
        Institution gautengTvet = saveInstitution(
                "Regional Discovery Gauteng Campus", "RDT-GP1",
                Institution.InstitutionType.PUBLIC_TVET_COLLEGE, "Gauteng", "Johannesburg");
        Institution gautengLegacyTvet = saveInstitution("Regional Discovery Gauteng Legacy", "RDT-GP2",
                Institution.InstitutionType.TVET_COLLEGE, "Gauteng", "Pretoria");
        saveInstitution("Regional Discovery KZN Campus", "RDT-KZN",
                Institution.InstitutionType.PUBLIC_TVET_COLLEGE, "KwaZulu-Natal", "Durban");
        saveInstitution("Regional Discovery University", "RDU",
                Institution.InstitutionType.UNIVERSITY, "Gauteng", "Johannesburg");
        saveInstitution("Regional Discovery Traditional University", "RDTU",
                Institution.InstitutionType.TRADITIONAL_UNIVERSITY, "Gauteng", "Johannesburg");
        saveInstitution("Regional Discovery Technology", "RDT",
                Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY, "Gauteng", "Pretoria");
        saveInstitution("Regional Discovery Public Institute", "RDPI",
                Institution.InstitutionType.OTHER_PUBLIC_TERTIARY_INSTITUTION, "Gauteng", "Pretoria");
        saveInstitution("Regional Discovery Private College", "RDPC",
                Institution.InstitutionType.PRIVATE_COLLEGE, "Gauteng", "Pretoria");
        addOpenCycle(gautengTvet, 2028);

        var tvetResults = directoryService.search(
                "Regional Discovery", Institution.InstitutionType.TVET_COLLEGE,
                "Gauteng", "OPEN", 2028, 0, 12);
        var targetIntakeResults = directoryService.search(
                "Regional Discovery", null, "Gauteng", null, 2028, 0, 12);
        var universityResults = directoryService.search(
                "Regional Discovery", Institution.InstitutionType.UNIVERSITY,
                "Gauteng", null, null, 0, 12);
        var otherPublicResults = directoryService.search(
                "Regional Discovery", Institution.InstitutionType.OTHER_PUBLIC_TERTIARY_INSTITUTION,
                "Gauteng", null, null, 0, 12);
        var allResults = directoryService.search(
                "Regional Discovery", null, null, null, null, 0, 2);
        var secondPage = directoryService.search(
                "Regional Discovery", null, null, null, null, 1, 2);

        assertEquals(List.of(gautengTvet.getId()),
                tvetResults.content().stream().map(entry -> entry.id()).toList());
        assertEquals(6, targetIntakeResults.totalElements());
        assertNotNull(targetIntakeResults.content().stream()
                .filter(entry -> entry.id().equals(gautengTvet.getId()))
                .findFirst().orElseThrow().relevantCycle());
        assertNull(targetIntakeResults.content().stream()
                .filter(entry -> entry.id().equals(gautengLegacyTvet.getId()))
                .findFirst().orElseThrow().relevantCycle());
        assertEquals(2028, targetIntakeResults.targetIntakeYear());
        assertEquals(2, universityResults.totalElements());
        assertEquals(1, otherPublicResults.totalElements());
        assertEquals(7, allResults.totalElements());
        assertEquals(4, allResults.totalPages());
        assertEquals(2, secondPage.content().size());
        assertTrue(allResults.content().stream()
                .noneMatch(firstPageEntry -> secondPage.content().stream()
                        .anyMatch(secondPageEntry -> secondPageEntry.id().equals(firstPageEntry.id()))));
    }

    private Institution saveInstitution(
            String name,
            String code,
            Institution.InstitutionType type,
            String province,
            String city) {
        Institution institution = new Institution();
        institution.setName(name);
        institution.setCode(code);
        institution.setType(type);
        institution.setProvince(province);
        institution.setCity(city);
        return institutionRepository.save(institution);
    }

    private void addOpenCycle(Institution institution, int intakeYear) {
        LocalDate today = LocalDate.now(clock);
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setInstitution(institution);
        cycle.setOwnerType(InstitutionApplicationCycle.OwnerType.INSTITUTION);
        cycle.setOwnerKey("INSTITUTION:" + institution.getId());
        cycle.setApplicationYear(today.getYear());
        cycle.setIntakeYear(intakeYear);
        cycle.setCycleType(InstitutionApplicationCycle.CycleType.MAIN);
        cycle.setCycleName("Main intake");
        cycle.setOpeningDate(today);
        cycle.setClosingDate(today.plusDays(10));
        cycleRepository.save(cycle);
    }
}
