package com.futurepath.service;

import com.futurepath.dto.StudentDTO;
import com.futurepath.entity.Student;
import com.futurepath.exception.ApiException;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.StudentDocumentRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.validation.StudentInputValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final ApplicationRequestRepository applicationRequestRepository;
    private final StudentDocumentRepository studentDocumentRepository;
    private final AuthSessionRepository authSessionRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    @Transactional(readOnly = true)
    public StudentDTO getStudentById(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", id));
        return convertToDTO(student);
    }

    @Transactional(readOnly = true)
    public List<StudentDTO> getAllStudents() {
        return studentRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public StudentDTO updateStudent(Long id, StudentDTO dto) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", id));

        if (dto.getFirstName() != null && !dto.getFirstName().isBlank()) {
            student.setFirstName(dto.getFirstName().trim());
        }
        if (dto.getLastName() != null && !dto.getLastName().isBlank()) {
            student.setLastName(dto.getLastName().trim());
        }
        if (dto.getIdentityDocumentType() != null && !dto.getIdentityDocumentType().isBlank()) {
            student.setIdentityDocumentType(dto.getIdentityDocumentType());
        }
        if (dto.getIdNumber() != null && !dto.getIdNumber().isBlank()) {
            String normalizedId = StudentInputValidator.validateIdentityNumber(
                    student.getIdentityDocumentType(), dto.getIdNumber());
            if (!Objects.equals(normalizedId, student.getIdNumber())
                    && studentRepository.existsByIdNumber(normalizedId)) {
                throw new ApiException(HttpStatus.CONFLICT, "ID_NUMBER_ALREADY_EXISTS",
                        "Another student already uses this ID or passport number.");
            }
            student.setIdNumber(normalizedId);
        }
        if (dto.getPhoneNumber() != null && !dto.getPhoneNumber().isBlank()) {
            student.setPhoneNumber(StudentInputValidator.normalizePhone(
                    dto.getPhoneNumber(), "Cellphone number"));
        }
        if (dto.getGuardianName() != null) {
            student.setGuardianName(dto.getGuardianName());
        }
        if (dto.getGuardianPhone() != null) {
            student.setGuardianPhone(dto.getGuardianPhone().isBlank()
                    ? null
                    : StudentInputValidator.normalizePhone(dto.getGuardianPhone(), "Parent or guardian phone number"));
        }
        if (dto.getSchoolName() != null) {
            student.setSchoolName(dto.getSchoolName());
        }
        if (dto.getGradeLevel() != null && !dto.getGradeLevel().isBlank()) {
            student.setGradeLevel(dto.getGradeLevel());
        }
        if (dto.getProvince() != null && !dto.getProvince().isBlank()) {
            student.setProvince(dto.getProvince());
        }
        if (dto.getResidentialAddress() != null) {
            student.setResidentialAddress(dto.getResidentialAddress());
        }

        Student updated = studentRepository.save(student);
        return convertToDTO(updated);
    }

    @Transactional
    public void deleteStudent(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", id));

        studentDocumentRepository.deleteByStudent_Id(id);
        applicationRequestRepository.deleteAll(applicationRequestRepository.findByStudentId(id));

        userRepository.findByEmailIgnoreCase(student.getEmail()).ifPresent(user -> {
            passwordResetTokenRepository.deleteAllByUserId(user.getId());
            authSessionRepository.deleteAllByUserId(user.getId());
            userRepository.delete(user);
        });

        studentRepository.delete(student);
    }

    private StudentDTO convertToDTO(Student student) {
        StudentDTO dto = new StudentDTO();
        dto.setId(student.getId());
        dto.setFirstName(student.getFirstName());
        dto.setLastName(student.getLastName());
        dto.setIdNumber(student.getIdNumber());
        dto.setIdentityDocumentType(student.getIdentityDocumentType());
        dto.setPhoneNumber(student.getPhoneNumber());
        dto.setEmail(student.getEmail());
        dto.setGuardianName(student.getGuardianName());
        dto.setGuardianPhone(student.getGuardianPhone());
        dto.setSchoolName(student.getSchoolName());
        dto.setGradeLevel(student.getGradeLevel());
        dto.setProvince(student.getProvince());
        dto.setResidentialAddress(student.getResidentialAddress());
        return dto;
    }
}
