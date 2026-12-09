package com.futurepath.service;

import com.futurepath.dto.AuthResponseDTO;
import com.futurepath.dto.LoginRequestDTO;
import com.futurepath.dto.RegistrationRequestDTO;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;

    @Transactional
    public Optional<AuthResponseDTO> login(LoginRequestDTO request) {
        Optional<User> userResult = userRepository.findByEmail(request.getEmail());
        if (userResult.isEmpty()) {
            return Optional.empty();
        }

        User user = userResult.get();
        if (!user.getPassword().equals(request.getPassword()) || !user.getIsActive()) {
            return Optional.empty();
        }

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);
        Long studentId = user.getRole() == User.UserRole.STUDENT
                ? studentRepository.findByEmail(user.getEmail()).map(Student::getId).orElse(null)
                : null;

        return Optional.of(toResponse(user, studentId));
    }

    @Transactional
    public AuthResponseDTO registerStudent(RegistrationRequestDTO request) {
        if (userRepository.existsByEmail(request.getEmail()) || studentRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("An account already exists for this email");
        }
        if (studentRepository.existsByIdNumber(request.getIdNumber())) {
            throw new IllegalArgumentException("An account already exists for this ID or passport number");
        }

        String[] nameParts = request.getFullName().trim().split("\\s+", 2);
        Student student = new Student();
        student.setFirstName(nameParts[0]);
        student.setLastName(nameParts.length > 1 ? nameParts[1] : "");
        student.setEmail(request.getEmail());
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
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        user.setName(request.getFullName().trim());
        user.setRole(User.UserRole.STUDENT);
        user.setIsActive(true);
        User savedUser = userRepository.save(user);

        return toResponse(savedUser, savedStudent.getId());
    }

    private AuthResponseDTO toResponse(User user, Long studentId) {
        return new AuthResponseDTO(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole().toString(),
                studentId
        );
    }
}
