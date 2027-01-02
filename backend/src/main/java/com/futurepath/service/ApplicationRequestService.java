package com.futurepath.service;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.Student;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ApplicationRequestService {

    private final ApplicationRequestRepository requestRepository;
    private final StudentRepository studentRepository;
    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository courseRepository;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<ApplicationRequestDTO> getAllRequests() {
        return requestRepository.findAll().stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicationRequestDTO getRequestById(Long id) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));
        return convertToDTO(request);
    }

    @Transactional(readOnly = true)
    public List<ApplicationRequestDTO> getRequestsByStudentId(Long studentId) {
        return requestRepository.findByStudentIdOrderByCreatedAtDesc(studentId).stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApplicationRequestDTO> getRequestsByStatus(ApplicationRequest.RequestStatus status) {
        return requestRepository.findByStatus(status).stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional
    public ApplicationRequestDTO createRequest(ApplicationRequestDTO dto) {
        Student student = studentRepository.findById(dto.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", dto.getStudentId()));

        if (isBlank(student.getFirstName()) || isBlank(student.getLastName()) || isBlank(student.getIdNumber())
                || isBlank(student.getEmail()) || isBlank(student.getPhoneNumber())) {
            throw new IllegalArgumentException(
                    "Complete your name, identity document, email, and cellphone details before requesting assistance");
        }

        Institution institution = resolveInstitution(dto);
        List<Institution> institutionPreferences = resolveInstitutions(
                dto.getInstitutionPreferenceIds(), dto.getServiceType());
        if (institution != null && isPublicApplicationInstitution(institution.getType())
                && institutionPreferences.stream().noneMatch(preferred -> preferred.getId().equals(institution.getId()))) {
            institutionPreferences.add(institution);
        }
        List<InstitutionCourse> coursePreferences = resolveCoursePreferences(
                dto.getCoursePreferenceIds(), institution, dto.getServiceType());

        ApplicationRequest request = new ApplicationRequest();
        request.setStudent(student);
        request.setInstitution(institution);
        request.setInstitutionPreferences(institutionPreferences);
        request.setCoursePreferences(coursePreferences);
        request.setServiceType(dto.getServiceType());
        request.setTargetInstitution(institution == null ? null : institution.getName());
        request.setStudentNotes(dto.getStudentNotes());
        request.setStatus(ApplicationRequest.RequestStatus.PENDING);
        request.setDocumentsUploaded(false);

        return convertToDTO(requestRepository.save(request));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private List<Institution> resolveInstitutions(
            List<Long> ids, ApplicationRequest.ServiceType serviceType) {
        List<Long> uniqueIds = uniqueIds(ids, "institution");
        List<Institution> institutions = new ArrayList<>(institutionRepository.findAllById(uniqueIds));
        if (institutions.size() != uniqueIds.size()
                || institutions.stream().anyMatch(institution ->
                        !isSupportedInstitutionForService(institution.getType(), serviceType))) {
            throw new IllegalArgumentException("Selected institution preferences are invalid");
        }
        return institutions;
    }

    private List<InstitutionCourse> resolveCoursePreferences(
            List<Long> ids,
            Institution institution,
            ApplicationRequest.ServiceType serviceType) {
        List<Long> uniqueIds = uniqueIds(ids, "course");
        boolean courseSelectionApplies = serviceType == ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION
                || serviceType == ApplicationRequest.ServiceType.TVET_APPLICATION;
        if (!courseSelectionApplies) {
            if (!uniqueIds.isEmpty()) {
                throw new IllegalArgumentException("Course preferences are not available for this service");
            }
            return List.of();
        }
        if (institution == null) {
            throw new IllegalArgumentException("Select a public institution before choosing courses");
        }

        int availableCourseCount = Math.toIntExact(courseRepository.countByInstitutionId(institution.getId()));
        int requiredPreferenceCount = Math.min(3, availableCourseCount);
        if (uniqueIds.size() != requiredPreferenceCount) {
            throw new IllegalArgumentException(availableCourseCount == 0
                    ? "No courses are currently listed for this institution; submit without course preferences"
                    : "Select " + requiredPreferenceCount + " distinct course preferences");
        }

        Map<Long, InstitutionCourse> coursesById = new HashMap<>();
        courseRepository.findAllById(uniqueIds).forEach(course -> coursesById.put(course.getId(), course));
        if (coursesById.size() != uniqueIds.size()) {
            throw new IllegalArgumentException("One or more selected courses are no longer available");
        }
        List<InstitutionCourse> coursesInPreferenceOrder = uniqueIds.stream()
                .map(coursesById::get)
                .toList();
        if (coursesInPreferenceOrder.stream()
                .anyMatch(course -> !course.getInstitution().getId().equals(institution.getId()))) {
            throw new IllegalArgumentException("Each course preference must belong to the selected institution");
        }
        return coursesInPreferenceOrder;
    }

    private List<Long> uniqueIds(List<Long> ids, String selectionType) {
        if (ids == null) return List.of();
        if (ids.stream().anyMatch(id -> id == null || id < 1)) {
            throw new IllegalArgumentException("Selected " + selectionType + " identifiers are invalid");
        }
        List<Long> uniqueIds = new ArrayList<>(new LinkedHashSet<>(ids));
        if (uniqueIds.size() != ids.size()) {
            throw new IllegalArgumentException("Select distinct " + selectionType + " preferences");
        }
        return uniqueIds;
    }

    private boolean isPublicApplicationInstitution(Institution.InstitutionType type) {
        return type == Institution.InstitutionType.UNIVERSITY
                || type == Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY
                || type == Institution.InstitutionType.PUBLIC_TVET_COLLEGE;
    }

    private boolean isSupportedInstitutionForService(
            Institution.InstitutionType type, ApplicationRequest.ServiceType serviceType) {
        return switch (serviceType) {
            case UNIVERSITY_APPLICATION -> type == Institution.InstitutionType.UNIVERSITY
                    || type == Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY;
            case TVET_APPLICATION -> type == Institution.InstitutionType.PUBLIC_TVET_COLLEGE;
            case CAO_APPLICATION, NSFAS_GUIDANCE -> false;
        };
    }

    private Institution resolveInstitution(ApplicationRequestDTO dto) {
        ApplicationRequest.ServiceType serviceType = dto.getServiceType();
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type is required");
        }

        if (serviceType == ApplicationRequest.ServiceType.NSFAS_GUIDANCE) {
            return null;
        }
        if (dto.getInstitutionId() == null) {
            throw new IllegalArgumentException("Select an institution for this service");
        }

        Institution institution = institutionRepository.findById(dto.getInstitutionId())
                .orElseThrow(() -> new ResourceNotFoundException("Institution", "id", dto.getInstitutionId()));
        boolean supportedType = switch (serviceType) {
            case CAO_APPLICATION -> institution.getType() == Institution.InstitutionType.CAO;
            case TVET_APPLICATION -> institution.getType() == Institution.InstitutionType.PUBLIC_TVET_COLLEGE;
            case UNIVERSITY_APPLICATION -> institution.getType() == Institution.InstitutionType.UNIVERSITY
                    || institution.getType() == Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY;
            case NSFAS_GUIDANCE -> false;
        };
        if (!supportedType) {
            throw new IllegalArgumentException("The selected institution does not match the requested service");
        }
        return institution;
    }

    @Transactional
    public ApplicationRequestDTO updateRequestStatus(
            Long id, ApplicationRequest.RequestStatus status, String adminNotes) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));

        if (status == ApplicationRequest.RequestStatus.DOCUMENTS_REQUIRED
                && (adminNotes == null || adminNotes.isBlank())) {
            throw new IllegalArgumentException("List the documents needed in the student update");
        }

        request.setStatus(status);
        if (adminNotes != null) {
            request.setAdminNotes(adminNotes);
        }
        if (status == ApplicationRequest.RequestStatus.SUBMITTED && request.getSubmittedToUniversityAt() == null) {
            request.setSubmittedToUniversityAt(LocalDateTime.now());
        }

        ApplicationRequest updatedRequest = requestRepository.save(request);
        notificationService.notifyApplicationStatusChanged(updatedRequest);
        return convertToDTO(updatedRequest);
    }

    @Transactional
    public void sendStudentUpdate(Long id, String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Enter a message or request for the student");
        }
        if (message.length() > 2000) {
            throw new IllegalArgumentException("Student updates must be 2000 characters or fewer");
        }

        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));
        request.setAdminNotes(message.trim());
        requestRepository.save(request);
    }

    @Transactional
    public ApplicationRequestDTO assignAdmin(Long id, String adminName) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));

        request.setAdminAssigned(adminName);
        request.setStatus(ApplicationRequest.RequestStatus.IN_PROGRESS);

        ApplicationRequest updatedRequest = requestRepository.save(request);
        notificationService.notifyApplicationStatusChanged(updatedRequest);
        return convertToDTO(updatedRequest);
    }

    @Transactional
    public ApplicationRequestDTO updateDocumentStatus(Long id, Boolean uploaded) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));

        request.setDocumentsUploaded(uploaded);
        return convertToDTO(requestRepository.save(request));
    }

    @Transactional
    public void deleteRequest(Long id) {
        if (!requestRepository.existsById(id)) {
            throw new ResourceNotFoundException("Application Request", "id", id);
        }
        requestRepository.deleteById(id);
    }

    private ApplicationRequestDTO convertToDTO(ApplicationRequest request) {
        ApplicationRequestDTO dto = new ApplicationRequestDTO();
        dto.setId(request.getId());
        dto.setStudentId(request.getStudent().getId());
        dto.setStudentName(request.getStudent().getFirstName() + " " + request.getStudent().getLastName());
        dto.setStudentEmail(request.getStudent().getEmail());
        dto.setStudentPhoneNumber(request.getStudent().getPhoneNumber());
        dto.setIdentityDocumentType(request.getStudent().getIdentityDocumentType());
        dto.setStudentIdNumber(request.getStudent().getIdNumber());
        dto.setSchoolName(request.getStudent().getSchoolName());
        dto.setGradeLevel(request.getStudent().getGradeLevel());
        dto.setProvince(request.getStudent().getProvince());
        dto.setResidentialAddress(request.getStudent().getResidentialAddress());
        dto.setGuardianName(request.getStudent().getGuardianName());
        dto.setGuardianPhone(request.getStudent().getGuardianPhone());
        dto.setInstitutionId(request.getInstitution() == null ? null : request.getInstitution().getId());
        dto.setInstitutionName(request.getInstitution() == null
                ? request.getTargetInstitution()
                : request.getInstitution().getName());
        dto.setInstitutionPreferenceIds(request.getInstitutionPreferences().stream()
                .map(Institution::getId).toList());
        dto.setInstitutionPreferences(request.getInstitutionPreferences().stream()
                .map(Institution::getName).toList());
        dto.setCoursePreferenceIds(request.getCoursePreferences().stream()
                .map(InstitutionCourse::getId).toList());
        dto.setCoursePreferences(request.getCoursePreferences().stream()
                .map(course -> course.getInstitution().getName() + " — " + course.getName()).toList());
        dto.setServiceType(request.getServiceType());
        dto.setTargetInstitution(request.getTargetInstitution());
        dto.setStatus(request.getStatus());
        dto.setCourseChoice1(request.getCourseChoice1());
        dto.setCourseChoice2(request.getCourseChoice2());
        dto.setCourseChoice3(request.getCourseChoice3());
        dto.setStudentNotes(request.getStudentNotes());
        dto.setAdminNotes(request.getAdminNotes());
        dto.setDocumentsUploaded(request.getDocumentsUploaded());
        dto.setAdminAssigned(request.getAdminAssigned());
        dto.setReferenceNumber(request.getReferenceNumber());
        dto.setSubmittedToUniversityAt(request.getSubmittedToUniversityAt());
        dto.setCreatedAt(request.getCreatedAt());
        dto.setUpdatedAt(request.getUpdatedAt());
        return dto;
    }
}
