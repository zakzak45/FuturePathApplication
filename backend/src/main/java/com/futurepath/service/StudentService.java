package com.futurepath.service;

import com.futurepath.dto.StudentDTO;
import com.futurepath.entity.Student;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentService {
    
    private final StudentRepository studentRepository;

    @Transactional(readOnly = true)
    public StudentDTO getStudentById(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", id));
        return convertToDTO(student);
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
