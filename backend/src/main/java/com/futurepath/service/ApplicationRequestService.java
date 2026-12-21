package com.futurepath.service;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Bursary;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.Student;
import com.futurepath.entity.StudentSubjectMark;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.BursaryRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ApplicationRequestService {
    
    private final ApplicationRequestRepository requestRepository;
    private final StudentRepository studentRepository;
    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository courseRepository;
    private final BursaryRepository bursaryRepository;
    private final NotificationService notificationService;

    @Value("${app.pricing.university}")
    private Integer universityPrice;

    @Value("${app.pricing.tvet}")
    private Integer tvetPrice;

    @Value("${app.pricing.nsfas}")
    private Integer nsfasPrice;

    @Value("${app.pricing.cao}")
    private Integer caoPrice;
    
    @Transactional(readOnly = true)
    public List<ApplicationRequestDTO> getAllRequests() {
        return requestRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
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
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<ApplicationRequestDTO> getRequestsByStatus(ApplicationRequest.RequestStatus status) {
        return requestRepository.findByStatus(status).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<ApplicationRequestDTO> getPendingPayments() {
        return requestRepository.findByPaymentReceived(false).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional
    public ApplicationRequestDTO createRequest(ApplicationRequestDTO dto) {
        Student student = studentRepository.findById(dto.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", dto.getStudentId()));

        if (isBlank(student.getFirstName()) || isBlank(student.getLastName()) || isBlank(student.getIdNumber())
                || isBlank(student.getEmail()) || isBlank(student.getPhoneNumber())) {
            throw new IllegalArgumentException("Complete your name, identity document, email, and cellphone details before requesting assistance");
        }
        
        if (dto.getServiceType() != ApplicationRequest.ServiceType.NSFAS_GUIDANCE
                && (dto.getCourseChoice1() == null || dto.getCourseChoice1().isBlank())) {
            throw new IllegalArgumentException("A first course or study choice is required");
        }
        if (dto.getOtherBursaries() != null && dto.getOtherBursaries().length() > 1000) {
            throw new IllegalArgumentException("Other bursary preferences must be 1000 characters or fewer");
        }

        Institution institution = resolveInstitution(dto);
        List<Institution> institutionPreferences = resolveInstitutions(dto.getInstitutionPreferenceIds());
        if (institution != null && institution.getType() == Institution.InstitutionType.UNIVERSITY
                && institutionPreferences.stream().noneMatch(preferred -> preferred.getId().equals(institution.getId()))) {
            institutionPreferences.add(institution);
        }
        List<InstitutionCourse> coursePreferences = resolveCourses(dto.getCoursePreferenceIds());
        if (coursePreferences.stream().anyMatch(course -> institutionPreferences.stream()
                .noneMatch(preferred -> preferred.getId().equals(course.getInstitution().getId())))) {
            throw new IllegalArgumentException("Select the institution or college for every chosen course");
        }
        List<Bursary> bursaryPreferences = resolveBursaries(dto.getBursaryPreferenceIds());
        List<StudentSubjectMark> subjectMarks = resolveSubjectMarks(dto.getSubjectMarks());
        
        ApplicationRequest request = new ApplicationRequest();
        request.setStudent(student);
        request.setInstitution(institution);
        request.setInstitutionPreferences(institutionPreferences);
        request.setCoursePreferences(coursePreferences);
        request.setBursaryPreferences(bursaryPreferences);
        request.setSubjectMarks(subjectMarks);
        request.setOtherBursaries(dto.getOtherBursaries());
        request.setServiceType(dto.getServiceType());
        request.setTargetInstitution(dto.getTargetInstitution());
        request.setAssistanceFee(calculateAssistanceFee(dto.getServiceType()));
        request.setCourseChoice1(dto.getCourseChoice1());
        request.setCourseChoice2(dto.getCourseChoice2());
        request.setCourseChoice3(dto.getCourseChoice3());
        request.setStudentNotes(dto.getStudentNotes());
        request.setStatus(ApplicationRequest.RequestStatus.PENDING);
        request.setDocumentsUploaded(false);
        request.setPaymentReceived(false);
        
        ApplicationRequest savedRequest = requestRepository.save(request);
        return convertToDTO(savedRequest);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private List<Institution> resolveInstitutions(List<Long> ids) {
        List<Long> uniqueIds = uniqueIds(ids, "institution");
        List<Institution> institutions = new ArrayList<>(institutionRepository.findAllById(uniqueIds));
        if (institutions.size() != uniqueIds.size()
                || institutions.stream().anyMatch(institution -> institution.getType() == Institution.InstitutionType.CAO)) {
            throw new IllegalArgumentException("Selected institution preferences are invalid");
        }
        return institutions;
    }

    private List<InstitutionCourse> resolveCourses(List<Long> ids) {
        List<Long> uniqueIds = uniqueIds(ids, "course");
        List<InstitutionCourse> courses = new ArrayList<>(courseRepository.findAllById(uniqueIds));
        if (courses.size() != uniqueIds.size()) {
            throw new IllegalArgumentException("One or more selected courses are no longer available");
        }
        return courses;
    }

    private List<Bursary> resolveBursaries(List<Long> ids) {
        List<Long> uniqueIds = uniqueIds(ids, "bursary");
        List<Bursary> bursaries = new ArrayList<>(bursaryRepository.findAllById(uniqueIds));
        if (bursaries.size() != uniqueIds.size()) {
            throw new IllegalArgumentException("One or more selected bursaries are no longer available");
        }
        return bursaries;
    }

    private List<Long> uniqueIds(List<Long> ids, String selectionType) {
        if (ids == null) return List.of();
        if (ids.stream().anyMatch(id -> id == null || id < 1)) {
            throw new IllegalArgumentException("Selected " + selectionType + " identifiers are invalid");
        }
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }

    private List<StudentSubjectMark> resolveSubjectMarks(List<StudentSubjectMark> marks) {
        if (marks == null) return List.of();
        LinkedHashSet<String> subjectNames = new LinkedHashSet<>();
        for (StudentSubjectMark subject : marks) {
            if (subject.getSubjectName() == null || subject.getSubjectName().isBlank()
                    || subject.getSubjectName().length() > 255
                    || subject.getMark() == null || subject.getMark() < 0 || subject.getMark() > 100
                    || subject.getLifeOrientation() == null) {
                throw new IllegalArgumentException("Each submitted subject needs a name, mark from 0 to 100, and Life Orientation selection");
            }
            if (!subjectNames.add(subject.getSubjectName().trim().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Subject names must be unique in the submitted marks");
            }
        }
        return new ArrayList<>(marks);
    }

    private Institution resolveInstitution(ApplicationRequestDTO dto) {
        ApplicationRequest.ServiceType serviceType = dto.getServiceType();
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type is required");
        }

        if (serviceType == ApplicationRequest.ServiceType.NSFAS_GUIDANCE) {
            return null;
        }
        if (serviceType == ApplicationRequest.ServiceType.TVET_APPLICATION) {
            if (dto.getTargetInstitution() == null || dto.getTargetInstitution().isBlank()) {
                throw new IllegalArgumentException("TVET college name is required");
            }
            return null;
        }
        if (dto.getInstitutionId() == null) {
            throw new IllegalArgumentException("Select an institution for this service");
        }

        Institution institution = institutionRepository.findById(dto.getInstitutionId())
                .orElseThrow(() -> new ResourceNotFoundException("Institution", "id", dto.getInstitutionId()));
        Institution.InstitutionType expectedType = serviceType == ApplicationRequest.ServiceType.CAO_APPLICATION
                ? Institution.InstitutionType.CAO
                : Institution.InstitutionType.UNIVERSITY;
        if (institution.getType() != expectedType) {
            throw new IllegalArgumentException("The selected institution does not match the requested service");
        }
        return institution;
    }

    private BigDecimal calculateAssistanceFee(ApplicationRequest.ServiceType serviceType) {
        int fee = switch (serviceType) {
            case UNIVERSITY_APPLICATION -> universityPrice;
            case TVET_APPLICATION -> tvetPrice;
            case NSFAS_GUIDANCE -> nsfasPrice;
            case CAO_APPLICATION -> caoPrice;
        };
        return BigDecimal.valueOf(fee);
    }
    
    @Transactional
    public ApplicationRequestDTO updateRequestStatus(Long id, ApplicationRequest.RequestStatus status, String adminNotes) {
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
    public ApplicationRequestDTO updatePaymentStatus(Long id, Boolean received) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));
        
        request.setPaymentReceived(received);
        
        ApplicationRequest updatedRequest = requestRepository.save(request);
        return convertToDTO(updatedRequest);
    }
    
    @Transactional
    public ApplicationRequestDTO updateDocumentStatus(Long id, Boolean uploaded) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));
        
        request.setDocumentsUploaded(uploaded);
        
        ApplicationRequest updatedRequest = requestRepository.save(request);
        return convertToDTO(updatedRequest);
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
        dto.setBursaryPreferenceIds(request.getBursaryPreferences().stream()
                .map(Bursary::getId).toList());
        dto.setBursaryPreferences(request.getBursaryPreferences().stream()
                .map(Bursary::getName).toList());
        dto.setSubjectMarks(request.getSubjectMarks());
        dto.setOtherBursaries(request.getOtherBursaries());
        dto.setServiceType(request.getServiceType());
        dto.setTargetInstitution(request.getTargetInstitution());
        dto.setAssistanceFee(request.getAssistanceFee());
        dto.setStatus(request.getStatus());
        dto.setCourseChoice1(request.getCourseChoice1());
        dto.setCourseChoice2(request.getCourseChoice2());
        dto.setCourseChoice3(request.getCourseChoice3());
        dto.setStudentNotes(request.getStudentNotes());
        dto.setAdminNotes(request.getAdminNotes());
        dto.setDocumentsUploaded(request.getDocumentsUploaded());
        dto.setPaymentReceived(request.getPaymentReceived());
        dto.setAdminAssigned(request.getAdminAssigned());
        dto.setReferenceNumber(request.getReferenceNumber());
        dto.setSubmittedToUniversityAt(request.getSubmittedToUniversityAt());
        dto.setCreatedAt(request.getCreatedAt());
        dto.setUpdatedAt(request.getUpdatedAt());
        return dto;
    }
}
