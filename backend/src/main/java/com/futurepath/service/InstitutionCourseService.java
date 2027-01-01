package com.futurepath.service;

import com.futurepath.dto.InstitutionCourseDTO;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.repository.InstitutionCourseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InstitutionCourseService {

    private final InstitutionCourseRepository courseRepository;

    @Transactional(readOnly = true)
    public List<InstitutionCourseDTO> getAllCourses() {
        return courseRepository.findAllWithInstitution().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InstitutionCourseDTO> getCoursesByInstitution(Long institutionId) {
        return courseRepository.findByInstitutionIdOrderByNameAsc(institutionId).stream()
                .map(this::toDto)
                .toList();
    }

    private InstitutionCourseDTO toDto(InstitutionCourse course) {
        InstitutionCourseDTO dto = new InstitutionCourseDTO();
        dto.setId(course.getId());
        dto.setInstitutionId(course.getInstitution().getId());
        dto.setInstitutionName(course.getInstitution().getName());
        dto.setName(course.getName());
        dto.setApplicationUrl(course.getApplicationUrl());
        return dto;
    }
}
