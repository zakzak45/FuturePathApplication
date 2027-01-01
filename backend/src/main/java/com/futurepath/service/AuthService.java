package com.futurepath.service;

import com.futurepath.dto.AuthResponseDTO;
import com.futurepath.dto.LoginRequestDTO;
import com.futurepath.dto.RegistrationRequestDTO;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.exception.AccountAccessException;
import com.futurepath.exception.ApiException;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.validation.StudentInputValidator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionTokenService sessionTokenService;
    private final TotpService totpService;
    private final EmailVerificationService emailVerificationService;

    public record TwoFactorSetup(String secret, String otpAuthUri) {}

    // A valid BCrypt hash used to keep login timing similar when the email does not exist.
    private static final String DUMMY_PASSWORD_HASH =
            "$2a$10$7EqJtq98hPqEX7fNZaFWoOa2ZKai0lFd9pR9m6Q3z1p6U4o5x7wq2";
    private static final String INVALID_CREDENTIALS_MESSAGE =
            "The email or password is incorrect. Check the details and try again.";
    private static final String GENERIC_REGISTRATION_MESSAGE =
            "Check your inbox for a verification link to activate your account. If you do not see it, check your spam folder or request a new link.";

    public AuthService(UserRepository userRepository,
                       StudentRepository studentRepository,
                       PasswordEncoder passwordEncoder,
                       SessionTokenService sessionTokenService,
                       TotpService totpService,
                       EmailVerificationService emailVerificationService) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionTokenService = sessionTokenService;
        this.totpService = totpService;
        this.emailVerificationService = emailVerificationService;
    }

    @Transactional
    public AuthResponseDTO login(LoginRequestDTO request) {
        String email = request.getEmail() == null ? "" : request.getEmail().trim();
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            // Perform a hash comparison so the response time does not reveal whether the email exists.
            passwordEncoder.matches(request.getPassword() == null ? "" : request.getPassword(),
                    DUMMY_PASSWORD_HASH);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    INVALID_CREDENTIALS_MESSAGE);
        }

        if (!isEncodedPassword(user.getPassword())
                || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS",
                    INVALID_CREDENTIALS_MESSAGE);
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AccountAccessException("This account is inactive. Contact a FuturePath administrator.");
        }
        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED",
                    "Verify your email address before signing in. Check your inbox for the verification link, or request a new one.");
        }
        if (user.getRole() == null) {
            throw new AccountAccessException("This account has no configured role. Contact a FuturePath administrator.");
        }

        if (Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            String code = request.getTwoFactorCode();
            if (code == null || code.isBlank()) {
                throw new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "TWO_FACTOR_REQUIRED",
                        "Two-factor authentication code is required.");
            }
            if (!totpService.verify(user.getTwoFactorSecret(), code)) {
                throw new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_TWO_FACTOR_CODE",
                        "The two-factor authentication code is invalid or expired.");
            }
        }

        Long studentId = null;
        if (user.getRole() == User.UserRole.STUDENT) {
            studentId = studentRepository.findByEmailIgnoreCase(user.getEmail())
                    .map(Student::getId)
                    .orElseThrow(() -> new AccountAccessException(
                            "Your student profile could not be found. Contact a FuturePath administrator."));
        }

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);
        SessionTokenService.IssuedSession session = sessionTokenService.issue(user, studentId);
        return toResponse(user, studentId, session);
    }

    @Transactional
    public AuthResponseDTO registerStudent(RegistrationRequestDTO request) {
        String fullName = StudentInputValidator.normalizeFullName(request.getFullName());
        StudentInputValidator.validatePassword(request.getPassword());
        String idNumber = StudentInputValidator.validateIdentityNumber(
                request.getIdentityDocumentType(), request.getIdNumber());
        String phoneNumber = StudentInputValidator.normalizePhone(
                request.getPhoneNumber(), "Cellphone number");
        String guardianPhone = request.getGuardianPhone() == null || request.getGuardianPhone().isBlank()
                ? null
                : StudentInputValidator.normalizePhone(request.getGuardianPhone(), "Parent or guardian phone number");

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        // Do not reveal whether the email already exists (prevents account enumeration).
        // Existing unverified accounts receive a fresh verification link instead.
        var existingUser = userRepository.findByEmailIgnoreCase(email);
        if (existingUser.isPresent() || studentRepository.existsByEmailIgnoreCase(email)) {
            String developmentVerificationUrl = existingUser
                    .filter(existing -> Boolean.TRUE.equals(existing.getIsActive())
                            && !Boolean.TRUE.equals(existing.getEmailVerified()))
                    .map(existing -> emailVerificationService.issueVerification(existing, true))
                    .orElse(null);
            return AuthResponseDTO.verificationPending(
                    email, GENERIC_REGISTRATION_MESSAGE, developmentVerificationUrl);
        }
        if (studentRepository.existsByIdNumber(idNumber)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ID_NUMBER_ALREADY_EXISTS",
                    "An account already exists with this ID or passport number.");
        }

        String[] nameParts = fullName.split("\\s+", 2);
        Student student = new Student();
        student.setFirstName(nameParts[0]);
        student.setLastName(nameParts.length > 1 ? nameParts[1] : "");
        student.setEmail(email);
        student.setPhoneNumber(phoneNumber);
        student.setIdentityDocumentType(request.getIdentityDocumentType());
        student.setIdNumber(idNumber);
        student.setSchoolName(request.getSchoolName());
        student.setGradeLevel(request.getGradeLevel());
        student.setProvince(request.getProvince());
        student.setResidentialAddress(request.getResidentialAddress());
        student.setGuardianName(request.getGuardianName());
        student.setGuardianPhone(guardianPhone);
        studentRepository.save(student);

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setName(fullName);
        user.setRole(User.UserRole.STUDENT);
        user.setIsActive(true);
        user.setEmailVerified(false);
        User savedUser = userRepository.save(user);

        String developmentVerificationUrl = emailVerificationService.issueVerification(savedUser, false);
        return AuthResponseDTO.verificationPending(
                email, GENERIC_REGISTRATION_MESSAGE, developmentVerificationUrl);
    }

    public void logout(String accessToken) {
        sessionTokenService.revoke(accessToken);
    }

    private boolean isEncodedPassword(String password) {
        return password != null && (password.startsWith("$2a$")
                || password.startsWith("$2b$")
                || password.startsWith("$2y$"));
    }

    @Transactional(readOnly = true)
    public boolean isTwoFactorEnabled(Long userId) {
        return userRepository.findById(userId)
                .map(user -> Boolean.TRUE.equals(user.getTwoFactorEnabled()))
                .orElse(false);
    }

    @Transactional
    public TwoFactorSetup setupTwoFactor(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccountAccessException("Account not found."));
        String secret = totpService.generateSecret();
        user.setTwoFactorSecret(secret);
        user.setTwoFactorEnabled(false);
        userRepository.save(user);
        String uri = totpService.otpAuthUri("FuturePath", user.getEmail(), secret);
        return new TwoFactorSetup(secret, uri);
    }

    @Transactional
    public void verifyAndEnableTwoFactor(Long userId, String code) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccountAccessException("Account not found."));
        if (user.getTwoFactorSecret() == null || user.getTwoFactorSecret().isBlank()) {
            throw new AccountAccessException("Two-factor setup has not been started.");
        }
        if (!totpService.verify(user.getTwoFactorSecret(), code)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_TWO_FACTOR_CODE",
                    "The two-factor authentication code is invalid or expired.");
        }
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
    }

    @Transactional
    public void disableTwoFactor(Long userId, String code) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccountAccessException("Account not found."));
        if (!Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            return;
        }
        if (!totpService.verify(user.getTwoFactorSecret(), code)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_TWO_FACTOR_CODE",
                    "The two-factor authentication code is invalid or expired.");
        }
        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(null);
        userRepository.save(user);
    }

    private AuthResponseDTO toResponse(
            User user,
            Long studentId,
            SessionTokenService.IssuedSession session) {
        return new AuthResponseDTO(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole().toString(),
                studentId,
                session.accessToken(),
                session.expiresAt(),
                false,
                null,
                null
        );
    }
}
