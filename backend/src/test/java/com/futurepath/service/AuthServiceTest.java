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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    @Mock
    private com.futurepath.repository.EmailVerificationTokenRepository emailVerificationTokenRepository;

    private FakeEmailService fakeEmailService;
    private SessionTokenService sessionTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        fakeEmailService = new FakeEmailService(new org.springframework.mock.env.MockEnvironment());
        sessionTokenService = new SessionTokenService(authSessionRepository);
        EmailVerificationService emailVerificationService = new EmailVerificationService(
                userRepository, emailVerificationTokenRepository, fakeEmailService, 24);
        authService = new AuthService(userRepository, studentRepository, passwordEncoder,
                sessionTokenService, new TotpService(), emailVerificationService);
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
    void registersUnverifiedStudentsAndSendsAVerificationEmailWithoutASession() {
        ReflectionTestUtils.setField(fakeEmailService, "exposeVerificationLinkInDevelopment", true);
        when(passwordEncoder.encode("new-password")).thenReturn(ENCODED_PASSWORD);
        when(userRepository.findByEmailIgnoreCase("new@example.com")).thenReturn(Optional.empty());
        when(studentRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(studentRepository.existsByIdNumber("P123456")).thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(23L);
            return user;
        });
        when(emailVerificationTokenRepository.save(any(com.futurepath.entity.EmailVerificationToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        RegistrationRequestDTO request = new RegistrationRequestDTO();
        request.setFullName("New Student");
        request.setEmail("new@example.com");
        request.setPassword("new-password");
        request.setIdentityDocumentType("PASSPORT");
        request.setIdNumber("P123456");
        request.setPhoneNumber("0821234567");

        AuthResponseDTO response = authService.registerStudent(request);

        assertNotNull(response);
        assertNull(response.getAccessToken());
        assertEquals(true, response.isVerificationRequired());
        assertTrue(response.getDevelopmentVerificationUrl().startsWith(
                "https://futurepath.test/verify-email?token="));
        verify(userRepository).save(org.mockito.ArgumentMatchers.argThat(
                user -> ENCODED_PASSWORD.equals(user.getPassword())
                        && Boolean.FALSE.equals(user.getEmailVerified())));
        verify(emailVerificationTokenRepository).deleteAllByUserId(23L);
        verify(emailVerificationTokenRepository).save(any(com.futurepath.entity.EmailVerificationToken.class));
        assertEquals(1, fakeEmailService.sentKinds.size());
        assertEquals("verification", fakeEmailService.sentKinds.get(0));
    }

    @Test
    void rejectsRegistrationWithoutASurnameBeforeSavingAnyRecords() {
        RegistrationRequestDTO request = new RegistrationRequestDTO();
        request.setFullName("Student");
        request.setPassword("new-password");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> authService.registerStudent(request));

        assertEquals("Enter your first name and surname.", exception.getMessage());
        verify(studentRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void doesNotRevealWhetherAnEmailIsAlreadyRegistered() {
        User existing = user(User.UserRole.STUDENT);
        existing.setEmail("taken@example.com");
        existing.setEmailVerified(true);
        when(userRepository.findByEmailIgnoreCase("taken@example.com")).thenReturn(Optional.of(existing));
        RegistrationRequestDTO request = new RegistrationRequestDTO();
        request.setFullName("Existing Student");
        request.setEmail("taken@example.com");
        request.setPassword("new-password");
        request.setIdentityDocumentType("PASSPORT");
        request.setIdNumber("P123456");
        request.setPhoneNumber("0821234567");

        AuthResponseDTO response = authService.registerStudent(request);

        assertNull(response.getAccessToken());
        assertEquals(true, response.isVerificationRequired());
        verify(userRepository, never()).save(any());
        verify(emailVerificationTokenRepository, never()).save(any());
        assertTrue(fakeEmailService.sentKinds.isEmpty());
    }

    @Test
    void rejectsLoginForUnverifiedAccountsUntilEmailIsVerified() {
        User user = user(User.UserRole.STUDENT);
        user.setEmailVerified(false);
        when(userRepository.findByEmailIgnoreCase("student@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct", ENCODED_PASSWORD)).thenReturn(true);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authService.login(request("student@example.com", "correct")));

        assertEquals("EMAIL_NOT_VERIFIED", exception.getCode());
        verify(userRepository, never()).save(any());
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
        user.setEmailVerified(true);
        return user;
    }

    private LoginRequestDTO request(String email, String password) {
        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }
}
