package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock
    private InstitutionRepository institutionRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    @Captor
    private ArgumentCaptor<Iterable<Institution>> savedInstitutions;

    @InjectMocks
    private DataInitializer dataInitializer;

    @Test
    void addsMissingRequestChoicesWithoutReplacingExistingOnes() {
        Institution existingInstitution = new Institution();
        existingInstitution.setCode("UJ");
        when(institutionRepository.findAll()).thenReturn(List.of(existingInstitution));
        when(userRepository.count()).thenReturn(1L);

        dataInitializer.run();

        verify(institutionRepository).saveAll(savedInstitutions.capture());
        List<Institution> saved = StreamSupport.stream(savedInstitutions.getValue().spliterator(), false)
                .toList();
        Set<String> savedCodes = saved.stream()
                .map(Institution::getCode)
                .collect(Collectors.toSet());

        assertEquals(26, saved.size());
        assertEquals(saved.size(), savedCodes.size());
        assertFalse(savedCodes.contains("UJ"));
        assertTrue(savedCodes.containsAll(Set.of("CUT", "RU", "SMU", "UFH", "UMP", "UNISA", "VUT", "UNIVEN", "CAO")));
        assertEquals(1, saved.stream()
                .filter(institution -> institution.getType() == Institution.InstitutionType.CAO)
                .count());
        assertEquals(25, saved.stream()
                .filter(institution -> institution.getType() == Institution.InstitutionType.UNIVERSITY)
                .count());
    }

    @Test
    void skipsDemoUsersWhenCredentialsAreNotConfigured() {
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(userRepository.count()).thenReturn(0L);

        dataInitializer.run();

        verify(userRepository, never()).saveAll(any());
        verify(studentRepository, never()).save(any());
    }

    @Test
    void seedsDemoUsersUsingConfiguredCredentials() {
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.invalid";
        String adminPassword = UUID.randomUUID().toString();
        String studentEmail = "student-" + UUID.randomUUID() + "@example.invalid";
        String studentPassword = UUID.randomUUID().toString();
        ReflectionTestUtils.setField(dataInitializer, "adminEmail", adminEmail);
        ReflectionTestUtils.setField(dataInitializer, "adminPassword", adminPassword);
        ReflectionTestUtils.setField(dataInitializer, "studentEmail", studentEmail);
        ReflectionTestUtils.setField(dataInitializer, "studentPassword", studentPassword);
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(userRepository.count()).thenReturn(0L);

        dataInitializer.run();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<User>> savedUsers = ArgumentCaptor.forClass(Iterable.class);
        verify(userRepository).saveAll(savedUsers.capture());
        List<User> users = StreamSupport.stream(savedUsers.getValue().spliterator(), false).toList();
        assertEquals(Set.of(adminEmail, studentEmail), users.stream()
                .map(User::getEmail)
                .collect(Collectors.toSet()));
        assertTrue(users.stream().anyMatch(user -> adminPassword.equals(user.getPassword())));
        assertTrue(users.stream().anyMatch(user -> studentPassword.equals(user.getPassword())));
    }

    @Test
    void rejectsPartiallyConfiguredDemoCredentials() {
        ReflectionTestUtils.setField(dataInitializer, "adminEmail", "admin@example.invalid");
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(userRepository.count()).thenReturn(0L);

        assertThrows(IllegalStateException.class, () -> dataInitializer.run());

        verify(userRepository, never()).saveAll(any());
        verify(studentRepository, never()).save(any());
    }
}
