package com.futurepath.service;

import com.futurepath.dto.InstitutionCourseDTO;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InstitutionCourseService {
    private final InstitutionCourseRepository courseRepository;
    private final InstitutionRepository institutionRepository;
    private final ApplicationRequestRepository requestRepository;

    @Transactional(readOnly = true)
    public List<InstitutionCourseDTO> getAllCourses() {
        return courseRepository.findAll().stream()
                .sorted(Comparator.comparing(course -> course.getInstitution().getName() + course.getName(),
                        String.CASE_INSENSITIVE_ORDER))
                .map(this::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InstitutionCourseDTO> getCoursesByInstitution(Long institutionId) {
        return courseRepository.findByInstitutionIdOrderByNameAsc(institutionId).stream()
                .map(this::toDTO)
                .toList();
    }

    @Transactional
    public InstitutionCourseDTO saveCourse(Long id, InstitutionCourseDTO dto) {
        if (dto.getName() == null || dto.getName().isBlank() || dto.getInstitutionId() == null
                || dto.getMinimumAps() == null || dto.getMinimumAps() < 0) {
            throw new IllegalArgumentException("Course name, institution, and non-negative minimum APS are required");
        }
        Institution institution = institutionRepository.findById(dto.getInstitutionId())
                .orElseThrow(() -> new ResourceNotFoundException("Institution", "id", dto.getInstitutionId()));
        var requirements = dto.getSubjectRequirements() == null ? List.<com.futurepath.entity.CourseSubjectRequirement>of()
                : dto.getSubjectRequirements();
        if (requirements.stream().anyMatch(requirement -> requirement.getSubjectName() == null
                || requirement.getSubjectName().isBlank() || requirement.getMinimumMark() == null
                || requirement.getMinimumMark() < 0 || requirement.getMinimumMark() > 100)) {
            throw new IllegalArgumentException("Each subject requirement needs a name and a minimum mark from 0 to 100");
        }

        InstitutionCourse course = id == null
                ? new InstitutionCourse()
                : courseRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Course", "id", id));
        course.setName(dto.getName().trim());
        course.setMinimumAps(dto.getMinimumAps());
        course.setRequirementsVerified(false);
        course.setInstitution(institution);
        course.setSubjectRequirements(new ArrayList<>(requirements));
        if (dto.getApplicationOpeningDate() != null && dto.getApplicationClosingDate() != null
                && dto.getApplicationClosingDate().isBefore(dto.getApplicationOpeningDate())) {
            throw new IllegalArgumentException("The course application closing date cannot be before the opening date");
        }
        course.setApplicationOpeningDate(dto.getApplicationOpeningDate());
        course.setApplicationClosingDate(dto.getApplicationClosingDate());
        course.setApplicationClosingTime(dto.getApplicationClosingTime());
        course.setApplicationUrl(dto.getApplicationUrl() == null || dto.getApplicationUrl().isBlank()
                ? null : dto.getApplicationUrl().trim());
        return toDTO(courseRepository.save(course));
    }

    @Transactional
    public void deleteCourse(Long id) {
        if (!courseRepository.existsById(id)) {
            throw new ResourceNotFoundException("Course", "id", id);
        }
        if (requestRepository.existsByCoursePreferences_Id(id)) {
            throw new IllegalArgumentException("This course is already selected on a student request and cannot be removed");
        }
        courseRepository.deleteById(id);
    }

    private InstitutionCourseDTO toDTO(InstitutionCourse course) {
        InstitutionCourseDTO dto = new InstitutionCourseDTO();
        dto.setId(course.getId());
        dto.setInstitutionId(course.getInstitution().getId());
        dto.setInstitutionName(course.getInstitution().getName());
        dto.setName(course.getName());
        dto.setMinimumAps(course.getMinimumAps());
        dto.setOfficialSourceUrl(course.getOfficialSourceUrl());
        dto.setRequirementsVerified(course.isRequirementsVerified());
        dto.setRequirementsSourceCheckedAt(course.getRequirementsSourceCheckedAt());
        dto.setSubjectRequirements(course.getSubjectRequirements());
        dto.setApplicationUrl(course.getApplicationUrl());
        dto.setApplicationOpeningDate(course.getApplicationOpeningDate());
        dto.setApplicationClosingDate(course.getApplicationClosingDate());
        dto.setApplicationClosingTime(course.getApplicationClosingTime());
        return dto;
    }
}
