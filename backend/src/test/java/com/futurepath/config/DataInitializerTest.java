package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionCourseRepository;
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
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import java.util.UUID;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock
    private InstitutionRepository institutionRepository;

    @Mock
    private InstitutionCourseRepository institutionCourseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Captor
    private ArgumentCaptor<Iterable<Institution>> savedInstitutions;

    @InjectMocks
    private DataInitializer dataInitializer;

    @Test
    void addsMissingChoicesAndAddsOfficialSourceMetadataWithoutReplacingExistingData() {
        Institution existingInstitution = new Institution();
        existingInstitution.setCode("UJ");
        existingInstitution.setName("University of Johannesburg");
        existingInstitution.setType(Institution.InstitutionType.UNIVERSITY);
        existingInstitution.setApsSubjectsToCount(6);
        when(institutionRepository.findAll()).thenReturn(List.of(existingInstitution));

        dataInitializer.run();

        verify(institutionRepository).saveAll(savedInstitutions.capture());
        List<Institution> saved = StreamSupport.stream(savedInstitutions.getValue().spliterator(), false)
                .toList();
        Set<String> savedCodes = saved.stream()
                .map(Institution::getCode)
                .collect(Collectors.toSet());

        assertEquals(27, saved.size());
        assertEquals(saved.size(), savedCodes.size());
        assertTrue(savedCodes.contains("UJ"));
        assertTrue(savedCodes.containsAll(Set.of("CUT", "RU", "SMU", "UFH", "UMP", "UNISA", "VUT", "UNIVEN", "CAO")));
        Institution savedUj = saved.stream()
                .filter(institution -> "UJ".equals(institution.getCode()))
                .findFirst()
                .orElseThrow();
        assertEquals("University of Johannesburg", savedUj.getName());
        assertEquals(6, savedUj.getApsSubjectsToCount());
        assertEquals("https://www.uj.ac.za/admission-aid/new/", savedUj.getOfficialAdmissionsUrl());
        assertEquals("NOT_CHECKED", savedUj.getAdmissionsSourceStatus());
        assertEquals(1, saved.stream()
                .filter(institution -> institution.getType() == Institution.InstitutionType.CAO)
                .count());
        assertEquals(26, saved.stream()
                .filter(institution -> institution.getType() == Institution.InstitutionType.UNIVERSITY)
                .count());
    }

    @Test
    void configuresOfficialWitsApsRulesAndSeedsVerifiedPrototypeCourses() {
        Institution wits = new Institution();
        wits.setId(13L);
        wits.setCode("WITS");
        wits.setName("University of the Witwatersrand");
        wits.setType(Institution.InstitutionType.UNIVERSITY);
        wits.setOfficialAdmissionsUrl("https://www.wits.ac.za/undergraduate/entry-requirements/");
        when(institutionRepository.findAll()).thenReturn(List.of(wits));
        when(institutionRepository.findByCode("WITS")).thenReturn(java.util.Optional.of(wits));
        when(institutionCourseRepository.findByInstitutionIdOrderByNameAsc(13L)).thenReturn(List.of());

        dataInitializer.run();

        assertTrue(wits.isApsRulesVerified());
        assertEquals(7, wits.getApsSubjectsToCount());
        assertEquals(true, wits.getLifeOrientationCounts());
        assertEquals(List.of(0, 3, 4, 5, 6, 7, 8),
                wits.getApsMarkBands().stream().map(band -> band.getPoints()).toList());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<InstitutionCourse> savedCourses = ArgumentCaptor.forClass(InstitutionCourse.class);
        verify(institutionCourseRepository, org.mockito.Mockito.times(3)).save(savedCourses.capture());
        List<InstitutionCourse> courses = savedCourses.getAllValues();
        assertEquals(Set.of(
                "Bachelor of Commerce (Accounting)",
                "Bachelor of Commerce (General)",
                "Bachelor of Commerce (Economics)"
        ), courses.stream().map(InstitutionCourse::getName).collect(Collectors.toSet()));
        assertTrue(courses.stream().allMatch(InstitutionCourse::isRequirementsVerified));
        assertTrue(courses.stream().allMatch(course -> course.getMinimumAps() == 38));
        assertTrue(courses.stream().allMatch(course -> course.getSubjectRequirements().size() == 2));
    }

    @Test
    void skipsDemoUsersWhenCredentialsAreNotConfigured() {
        when(institutionRepository.findAll()).thenReturn(List.of());

        dataInitializer.run();

        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsInitialAdminProvisioningWhenCredentialsNotConfigured() {
        when(institutionRepository.findAll()).thenReturn(List.of());
        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", "");
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", "");

        dataInitializer.run();

        verify(userRepository, never()).save(any());
    }

    @Test
    void provisionesInitialAdminWithConfiguredCredentials() {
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
    void skipsProvisioningIfAdminWithSameEmailAlreadyExists() {
        String adminEmail = "admin@example.invalid";
        User existing = new User();
        existing.setEmail(adminEmail);
        existing.setPassword("$2a$10$existinghash");
        existing.setRole(User.UserRole.ADMIN);
        existing.setIsActive(true);

        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", adminEmail);
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", "strong-password");
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(userRepository.findByEmailIgnoreCase(adminEmail)).thenReturn(Optional.of(existing));

        dataInitializer.run();

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void throwsExceptionIfEmailConfiguredButPasswordNotConfigured() {
        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", "admin@example.invalid");
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", "");
        when(institutionRepository.findAll()).thenReturn(List.of());

        assertThrows(IllegalStateException.class, () -> dataInitializer.run());

        verify(userRepository, never()).save(any());
    }

    @Test
    void throwsExceptionIfPasswordConfiguredButEmailNotConfigured() {
        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", "");
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", "strong-password");
        when(institutionRepository.findAll()).thenReturn(List.of());

        assertThrows(IllegalStateException.class, () -> dataInitializer.run());

        verify(userRepository, never()).save(any());
    }

    @Test
    void throwsExceptionIfAdminEmailMatchesNonAdminUser() {
        User existing = new User();
        existing.setEmail("admin@example.invalid");
        existing.setRole(User.UserRole.STUDENT);

        ReflectionTestUtils.setField(dataInitializer, "initialAdminEmail", "admin@example.invalid");
        ReflectionTestUtils.setField(dataInitializer, "initialAdminPassword", "strong-password");
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(userRepository.findByEmailIgnoreCase("admin@example.invalid")).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class, () -> dataInitializer.run());

        verify(userRepository, never()).save(any());
    }
}
