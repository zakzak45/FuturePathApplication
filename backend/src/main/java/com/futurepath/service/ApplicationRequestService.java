package com.futurepath.service;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Institution;
import com.futurepath.entity.Student;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ApplicationRequestService {
    
    private final ApplicationRequestRepository requestRepository;
    private final StudentRepository studentRepository;
    private final InstitutionRepository institutionRepository;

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
        
        if (dto.getServiceType() != ApplicationRequest.ServiceType.NSFAS_GUIDANCE
                && (dto.getCourseChoice1() == null || dto.getCourseChoice1().isBlank())) {
            throw new IllegalArgumentException("A first course or study choice is required");
        }

        Institution institution = resolveInstitution(dto);
        
        ApplicationRequest request = new ApplicationRequest();
        request.setStudent(student);
        request.setInstitution(institution);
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
        
        request.setStatus(status);
        if (adminNotes != null && !adminNotes.isEmpty()) {
            request.setAdminNotes(adminNotes);
        }
        
        if (status == ApplicationRequest.RequestStatus.SUBMITTED && request.getSubmittedToUniversityAt() == null) {
            request.setSubmittedToUniversityAt(LocalDateTime.now());
        }
        
        ApplicationRequest updatedRequest = requestRepository.save(request);
        return convertToDTO(updatedRequest);
    }
    
    @Transactional
    public ApplicationRequestDTO assignAdmin(Long id, String adminName) {
        ApplicationRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application Request", "id", id));
        
        request.setAdminAssigned(adminName);
        request.setStatus(ApplicationRequest.RequestStatus.IN_PROGRESS);
        
        ApplicationRequest updatedRequest = requestRepository.save(request);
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
