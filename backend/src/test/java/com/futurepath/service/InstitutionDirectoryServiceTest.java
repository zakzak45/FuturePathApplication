package com.futurepath.service;

import com.futurepath.dto.InstitutionCycleDTO;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstitutionDirectoryServiceTest {

    @Test
    void searchesNameCodeAndLocationAndReturnsOnlyExistingPublicIntakeYears() {
        Institution witwatersrand = institution(
                1L, "University of the Witwatersrand", "WITS", "Johannesburg",
                Institution.InstitutionType.UNIVERSITY);
        Institution capeTown = institution(
                2L, "University of Cape Town", "UCT", "Cape Town",
                Institution.InstitutionType.UNIVERSITY);
        Institution privateInstitution = institution(
                3L, "Private College", "PRIVATE", "Durban",
                Institution.InstitutionType.PRIVATE_COLLEGE);
        InstitutionApplicationCycle witsCycle = cycle(witwatersrand, 2027);
        InstitutionApplicationCycle uctCycle = cycle(capeTown, 2028);
        InstitutionApplicationCycle privateCycle = cycle(privateInstitution, 2030);
        InstitutionCycleDTO witsCycleDto = cycleDto(witwatersrand, 2027);
        InstitutionCycleDTO uctCycleDto = cycleDto(capeTown, 2028);
        InstitutionCycleDTO privateCycleDto = cycleDto(privateInstitution, 2030);

        InstitutionRepository institutionRepository = mock(InstitutionRepository.class);
        InstitutionApplicationCycleRepository cycleRepository = mock(InstitutionApplicationCycleRepository.class);
        InstitutionCycleService cycleService = mock(InstitutionCycleService.class);
        when(institutionRepository.findAll()).thenReturn(List.of(witwatersrand, capeTown, privateInstitution));
        when(cycleRepository.findByArchivedFalseAndOwnerTypeOrderByOpeningDateAsc(
                InstitutionApplicationCycle.OwnerType.INSTITUTION))
                .thenReturn(List.of(witsCycle, uctCycle, privateCycle));
        when(cycleService.toDto(witsCycle, false)).thenReturn(witsCycleDto);
        when(cycleService.toDto(uctCycle, false)).thenReturn(uctCycleDto);
        when(cycleService.toDto(privateCycle, false)).thenReturn(privateCycleDto);
        when(cycleService.cycleOrder()).thenReturn(Comparator.comparingInt(InstitutionCycleDTO::intakeYear));
        Clock clock = Clock.fixed(Instant.parse("2027-01-02T10:00:00Z"), ZoneId.of("Africa/Johannesburg"));
        InstitutionDirectoryService service = new InstitutionDirectoryService(
                institutionRepository, cycleRepository, cycleService, clock);

        var searchResult = service.search(" wits   johannesburg ", null, null, null, null, 0, 12);
        var intakeResult = service.search(null, null, null, null, 2028, 0, 12);

        assertEquals(List.of("University of the Witwatersrand"),
                searchResult.content().stream().map(entry -> entry.name()).toList());
        assertEquals(List.of(2027, 2028), searchResult.availableIntakeYears());
        assertEquals(List.of("University of Cape Town"),
                intakeResult.content().stream().map(entry -> entry.name()).toList());
    }

    private Institution institution(
            Long id, String name, String code, String city, Institution.InstitutionType type) {
        Institution institution = new Institution();
        institution.setId(id);
        institution.setName(name);
        institution.setCode(code);
        institution.setCity(city);
        institution.setType(type);
        return institution;
    }

    private InstitutionApplicationCycle cycle(Institution institution, int intakeYear) {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setInstitution(institution);
        cycle.setOwnerType(InstitutionApplicationCycle.OwnerType.INSTITUTION);
        cycle.setOwnerKey("INSTITUTION:" + institution.getId());
        cycle.setApplicationYear(2027);
        cycle.setIntakeYear(intakeYear);
        cycle.setCycleType(InstitutionApplicationCycle.CycleType.MAIN);
        cycle.setCycleName("Main intake");
        cycle.setReminderDaysBefore("14,7,3");
        return cycle;
    }

    private InstitutionCycleDTO cycleDto(Institution institution, int intakeYear) {
        return new InstitutionCycleDTO(
                institution.getId(),
                InstitutionApplicationCycle.OwnerType.INSTITUTION,
                institution.getId(),
                institution.getName(),
                2027,
                intakeYear,
                InstitutionApplicationCycle.CycleType.MAIN,
                "Main intake",
                null,
                null,
                null,
                null,
                false,
                2027,
                null,
                null,
                "DATES_NOT_ANNOUNCED",
                List.of(14, 7, 3),
                false);
    }
}
