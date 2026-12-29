package com.futurepath.service;

import com.futurepath.dto.AuthResponseDTO;
import com.futurepath.dto.LoginRequestDTO;
import com.futurepath.dto.RegistrationRequestDTO;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.exception.AccountAccessException;
import com.futurepath.exception.ApiException;
import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String ENCODED_PASSWORD = "$2a$10$test-password-hash";

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthSessionRepository authSessionRepository;

    private SessionTokenService sessionTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        sessionTokenService = new SessionTokenService(authSessionRepository);
        authService = new AuthService(userRepository, studentRepository, passwordEncoder,
                sessionTokenService, new TotpService());
    }

    @Test
    void signsInStudentUsingCaseInsensitiveEmailAndIncludesStudentId() {
        User user = user(User.UserRole.STUDENT);
        Student student = new Student();
        student.setId(17L);
        when(userRepository.findByEmailIgnoreCase("Student@example.com")).thenReturn(Optional.of(user));
        when(studentRepository.findByEmailIgnoreCase(user.getEmail())).thenReturn(Optional.of(student));
        when(passwordEncoder.matches("correct", ENCODED_PASSWORD)).thenReturn(true);

        AuthResponseDTO response = authService.login(request(" Student@example.com ", "correct"));

        assertEquals("STUDENT", response.getRole());
        assertEquals(17L, response.getStudentId());
        assertEquals(43, response.getAccessToken().length());
        assertNotNull(response.getExpiresAt());
        verify(userRepository).save(user);
    }

    @Test
    void signsInAdminWithoutLookingUpAStudentProfile() {
        User user = user(User.UserRole.ADMIN);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct", ENCODED_PASSWORD)).thenReturn(true);

        AuthResponseDTO response = authService.login(request("admin@example.com", "correct"));

        assertEquals("ADMIN", response.getRole());
        assertNull(response.getStudentId());
        verify(studentRepository, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void returnsAGenericErrorWhenNoAccountExistsForTheEmail() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authService.login(request("missing@example.com", "correct")));

        assertEquals("INVALID_CREDENTIALS", exception.getCode());
        assertEquals("The email or password is incorrect. Check the details and try again.",
                exception.getMessage());
        // The dummy hash comparison keeps timing similar to a real password check.
        verify(passwordEncoder).matches(org.mockito.ArgumentMatchers.eq("correct"),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void returnsTheSameGenericErrorWhenThePasswordIsIncorrect() {
        User user = user(User.UserRole.ADMIN);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("incorrect", ENCODED_PASSWORD)).thenReturn(false);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authService.login(request("admin@example.com", "incorrect")));

        assertEquals("INVALID_CREDENTIALS", exception.getCode());
        assertEquals("The email or password is incorrect. Check the details and try again.",
                exception.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void rejectsLegacyPlaintextPasswordsInsteadOfComparingThemInPlainText() {
        User user = user(User.UserRole.ADMIN);
        user.setPassword("correct");
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(user));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authService.login(request("admin@example.com", "correct")));

        assertEquals("INVALID_CREDENTIALS", exception.getCode());
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void registersStudentsWithHashedPasswordsAndAnAccessToken() {
        when(passwordEncoder.encode("new-password")).thenReturn(ENCODED_PASSWORD);
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> {
            Student student = invocation.getArgument(0);
            student.setId(17L);
            return student;
        });
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(23L);
            return user;
        });
        RegistrationRequestDTO request = new RegistrationRequestDTO();
        request.setFullName("New Student");
        request.setEmail("new@example.com");
        request.setPassword("new-password");
        request.setIdentityDocumentType("PASSPORT");
        request.setIdNumber("P123456");
        request.setPhoneNumber("0821234567");

        AuthResponseDTO response = authService.registerStudent(request);

        assertEquals(17L, response.getStudentId());
        assertNotNull(response.getAccessToken());
        verify(userRepository).save(org.mockito.ArgumentMatchers.argThat(
                user -> ENCODED_PASSWORD.equals(user.getPassword())));
    }

    @Test
    void givesInactiveAccountsAnActionableAccessError() {
        User user = user(User.UserRole.ADMIN);
        user.setIsActive(false);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct", ENCODED_PASSWORD)).thenReturn(true);

        AccountAccessException exception = assertThrows(
                AccountAccessException.class,
                () -> authService.login(request("admin@example.com", "correct")));

        assertEquals("This account is inactive. Contact a FuturePath administrator.", exception.getMessage());
    }

    @Test
    void explainsWhenAStudentAccountHasNoLinkedProfile() {
        User user = user(User.UserRole.STUDENT);
        when(userRepository.findByEmailIgnoreCase("student@example.com")).thenReturn(Optional.of(user));
        when(studentRepository.findByEmailIgnoreCase(user.getEmail())).thenReturn(Optional.empty());
        when(passwordEncoder.matches("correct", ENCODED_PASSWORD)).thenReturn(true);

        AccountAccessException exception = assertThrows(
                AccountAccessException.class,
                () -> authService.login(request("student@example.com", "correct")));

        assertEquals(
                "Your student profile could not be found. Contact a FuturePath administrator.",
                exception.getMessage());
    }

    private User user(User.UserRole role) {
        User user = new User();
        user.setId(1L);
        user.setEmail(role == User.UserRole.ADMIN ? "admin@example.com" : "student@example.com");
        user.setPassword(ENCODED_PASSWORD);
        user.setName("Test User");
        user.setRole(role);
        user.setIsActive(true);
        return user;
    }

    private LoginRequestDTO request(String email, String password) {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }
}
