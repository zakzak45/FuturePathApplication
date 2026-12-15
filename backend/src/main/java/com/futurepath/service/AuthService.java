package com.futurepath.service;

import com.futurepath.dto.AuthResponseDTO;
import com.futurepath.dto.LoginRequestDTO;
import com.futurepath.dto.RegistrationRequestDTO;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.exception.AccountAccessException;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionTokenService sessionTokenService;

    @Transactional
    public Optional<AuthResponseDTO> login(LoginRequestDTO request) {
        Optional<User> userResult = userRepository.findByEmailIgnoreCase(request.getEmail().trim());
        if (userResult.isEmpty()) {
            return Optional.empty();
        }

        User user = userResult.get();
        boolean legacyPassword = !isEncodedPassword(user.getPassword());
        boolean passwordMatches = legacyPassword
                ? Objects.equals(user.getPassword(), request.getPassword())
                : passwordEncoder.matches(request.getPassword(), user.getPassword());
        if (!passwordMatches) {
            return Optional.empty();
        }
        if (legacyPassword) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AccountAccessException("This account is inactive. Contact a FuturePath administrator.");
        }
        if (user.getRole() == null) {
            throw new AccountAccessException("This account has no configured role. Contact a FuturePath administrator.");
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
        return Optional.of(toResponse(user, studentId, session));
    }

    @Transactional
    public AuthResponseDTO registerStudent(RegistrationRequestDTO request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email) || studentRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("An account already exists for this email");
        }
        if (studentRepository.existsByIdNumber(request.getIdNumber())) {
            throw new IllegalArgumentException("An account already exists for this ID or passport number");
        }

        String[] nameParts = request.getFullName().trim().split("\\s+", 2);
        Student student = new Student();
        student.setFirstName(nameParts[0]);
        student.setLastName(nameParts.length > 1 ? nameParts[1] : "");
        student.setEmail(email);
        student.setPhoneNumber(request.getPhoneNumber());
        student.setIdentityDocumentType(request.getIdentityDocumentType());
        student.setIdNumber(request.getIdNumber());
        student.setSchoolName(request.getSchoolName());
        student.setGradeLevel(request.getGradeLevel());
        student.setProvince(request.getProvince());
        student.setResidentialAddress(request.getResidentialAddress());
        student.setGuardianName(request.getGuardianName());
        student.setGuardianPhone(request.getGuardianPhone());
        Student savedStudent = studentRepository.save(student);

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setName(request.getFullName().trim());
        user.setRole(User.UserRole.STUDENT);
        user.setIsActive(true);
        User savedUser = userRepository.save(user);

        SessionTokenService.IssuedSession session = sessionTokenService.issue(savedUser, savedStudent.getId());
        return toResponse(savedUser, savedStudent.getId(), session);
    }

    public void logout(String accessToken) {
        sessionTokenService.revoke(accessToken);
    }

    private boolean isEncodedPassword(String password) {
        return password != null && (password.startsWith("$2a$")
                || password.startsWith("$2b$")
                || password.startsWith("$2y$"));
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
                session.expiresAt()
        );
    }
}
