package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock
    private InstitutionRepository institutionRepository;

    @Mock
    private InstitutionCourseRepository institutionCourseRepository;

    @Mock
    private InstitutionApplicationCycleRepository cycleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Captor
    private ArgumentCaptor<Iterable<Institution>> savedInstitutions;

    @Captor
    private ArgumentCaptor<Iterable<InstitutionCourse>> savedCourses;

    @InjectMocks
    private DataInitializer dataInitializer;

    @Test
    void addsOnlyMissingRequestInstitutionChoices() {
        Institution existingInstitution = new Institution();
        existingInstitution.setCode("UJ");
        existingInstitution.setName("University of Johannesburg");
        existingInstitution.setType(Institution.InstitutionType.UNIVERSITY);
        when(institutionRepository.findAll()).thenReturn(List.of(existingInstitution));

        dataInitializer.run();

        verify(institutionRepository).saveAll(savedInstitutions.capture());
        List<Institution> saved = StreamSupport.stream(savedInstitutions.getValue().spliterator(), false).toList();
        Set<String> savedCodes = saved.stream().map(Institution::getCode).collect(Collectors.toSet());
        assertEquals(76, saved.size());
        assertEquals(saved.size(), savedCodes.size());
        assertFalse(savedCodes.contains("UJ"));
        assertTrue(savedCodes.containsAll(Set.of("WITS", "CUT", "RU", "UNISA", "CAO")));
        assertEquals(1, saved.stream()
                .filter(institution -> institution.getType() == Institution.InstitutionType.CAO)
                .count());
    }

    @Test
    void skipsSeedWhenInstitutionNameAlreadyExistsUnderAnotherCode() {
        Institution existingCollege = new Institution();
        existingCollege.setCode("OLD-TVET-BC");
        existingCollege.setName("Buffalo City TVET College");
        existingCollege.setType(Institution.InstitutionType.PUBLIC_TVET_COLLEGE);
        when(institutionRepository.findAll()).thenReturn(List.of(existingCollege));

        dataInitializer.run();

        verify(institutionRepository).saveAll(savedInstitutions.capture());
        List<Institution> saved = StreamSupport.stream(savedInstitutions.getValue().spliterator(), false).toList();
        assertEquals(76, saved.size());
        assertFalse(saved.stream().anyMatch(
                institution -> institution.getName().equals("Buffalo City TVET College")));
    }

    @Test
    void correctsKnownTechnologyUniversityTypesOnlyWhenNamesMatch() {
        Institution tshwane = new Institution();
        tshwane.setCode("TUT");
        tshwane.setName("Tshwane University of Technology");
        tshwane.setType(Institution.InstitutionType.UNIVERSITY);
        Institution customMangosuthu = new Institution();
        customMangosuthu.setCode("MUT");
        customMangosuthu.setName("Custom Institution Name");
        customMangosuthu.setType(Institution.InstitutionType.UNIVERSITY);
        when(institutionRepository.findAll()).thenReturn(List.of(tshwane, customMangosuthu));

        dataInitializer.run();

        assertEquals(Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY, tshwane.getType());
        assertEquals(Institution.InstitutionType.UNIVERSITY, customMangosuthu.getType());
        verify(institutionRepository, times(2)).saveAll(savedInstitutions.capture());
        List<Institution> corrected = StreamSupport.stream(
                savedInstitutions.getAllValues().get(0).spliterator(), false).toList();
        assertEquals(List.of(tshwane), corrected);
    }

    @Test
    void seedsOnlyMissingWitsCourseChoices() {
        Institution wits = new Institution();
        wits.setId(13L);
        wits.setCode("WITS");
        wits.setName("University of the Witwatersrand");
        wits.setType(Institution.InstitutionType.UNIVERSITY);
        when(institutionRepository.findAll()).thenReturn(List.of(wits));
        when(institutionRepository.findByCode("WITS")).thenReturn(Optional.of(wits));
        when(institutionCourseRepository.findByInstitutionIdOrderByNameAsc(13L)).thenReturn(List.of());

        dataInitializer.run();

        assertEquals("Johannesburg", wits.getCity());
        assertEquals("Gauteng", wits.getProvince());
        assertEquals("https://www.wits.ac.za/", wits.getWebsiteUrl());
        assertEquals("https://www.wits.ac.za/applications/", wits.getApplicationUrl());
        assertEquals("https://www.wits.ac.za/undergraduate/apply-to-wits/", wits.getOfficialAdmissionsUrl());
        verify(institutionCourseRepository).saveAll(savedCourses.capture());
        List<InstitutionCourse> courses = StreamSupport.stream(savedCourses.getValue().spliterator(), false).toList();
        assertEquals(Set.of(
                "Bachelor of Commerce (Accounting)",
                "Bachelor of Commerce (General)",
                "Bachelor of Commerce (Economics)"
        ), courses.stream().map(InstitutionCourse::getName).collect(Collectors.toSet()));
        assertTrue(courses.stream().allMatch(course -> course.getInstitution() == wits));

        ArgumentCaptor<InstitutionApplicationCycle> savedCycles =
                ArgumentCaptor.forClass(InstitutionApplicationCycle.class);
        verify(cycleRepository, atLeastOnce()).save(savedCycles.capture());
        InstitutionApplicationCycle witsCycle = savedCycles.getAllValues().stream()
                .filter(cycle -> cycle.getInstitution() == wits)
                .findFirst()
                .orElseThrow();
        assertEquals(2027, witsCycle.getApplicationYear());
        assertEquals(2028, witsCycle.getIntakeYear());
        assertEquals("Undergraduate applications", witsCycle.getCycleName());
        assertEquals(java.time.LocalDate.of(2027, 3, 1), witsCycle.getOpeningDate());
        assertNull(witsCycle.getClosingDate());
        assertEquals("https://www.wits.ac.za/undergraduate/apply-to-wits/", witsCycle.getOfficialSourceUrl());
        List<InstitutionApplicationCycle> nsfasCycles = savedCycles.getAllValues().stream()
                .filter(cycle -> cycle.getOwnerType() == InstitutionApplicationCycle.OwnerType.NSFAS)
                .toList();
        assertTrue(nsfasCycles.stream().anyMatch(cycle ->
                cycle.getApplicationYear() == 2025 && cycle.getIntakeYear() == 2026));
        assertTrue(nsfasCycles.stream().anyMatch(cycle ->
                cycle.getApplicationYear() == 2026 && cycle.getIntakeYear() == 2027));
    }

    @Test
    void doesNotWriteWitsCourseSeedsWhenTheyAlreadyExist() {
        Institution wits = new Institution();
        wits.setId(13L);
        wits.setCode("WITS");
        wits.setType(Institution.InstitutionType.UNIVERSITY);
        when(institutionRepository.findAll()).thenReturn(List.of(wits));
        when(institutionRepository.findByCode("WITS")).thenReturn(Optional.of(wits));
        when(institutionCourseRepository.findByInstitutionIdOrderByNameAsc(13L)).thenReturn(List.of(
                course(wits, "Bachelor of Commerce (Accounting)"),
                course(wits, "Bachelor of Commerce (General)"),
                course(wits, "Bachelor of Commerce (Economics)")
        ));

        dataInitializer.run();

        verify(institutionCourseRepository, never()).saveAll(any());
    }

    @Test
    void skipsProvisioningWhenInitialAdminCredentialsAreNotConfigured() {
        when(institutionRepository.findAll()).thenReturn(List.of());

        dataInitializer.run();

        verify(userRepository, never()).save(any());
    }

    @Test
    void provisionsAnInitialAdminWithConfiguredCredentials() {
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.invalid";
        String adminPassword = UUID.randomUUID().toString();
        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", adminEmail);
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", adminPassword);
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(userRepository.findByEmailIgnoreCase(adminEmail.toLowerCase())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(adminPassword)).thenReturn("hashed-admin");

        dataInitializer.run();

        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUser.capture());
        User admin = savedUser.getValue();
        assertEquals(adminEmail.toLowerCase(), admin.getEmail());
        assertEquals("hashed-admin", admin.getPassword());
        assertEquals(User.UserRole.ADMIN, admin.getRole());
        assertTrue(admin.getIsActive());
        assertFalse(admin.getTwoFactorEnabled());
    }

    @Test
    void rejectsIncompleteInitialAdminCredentials() {
        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", "admin@example.invalid");
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", "");
        when(institutionRepository.findAll()).thenReturn(List.of());

        assertThrows(IllegalStateException.class, () -> dataInitializer.run());

        verify(userRepository, never()).save(any());
    }

    private InstitutionCourse course(Institution institution, String name) {
        InstitutionCourse course = new InstitutionCourse();
        course.setInstitution(institution);
        course.setName(name);
        return course;
    }
}
