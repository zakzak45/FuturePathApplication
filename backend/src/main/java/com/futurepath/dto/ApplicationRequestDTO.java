package com.futurepath.dto;

import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.StudentSubjectMark;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationRequestDTO {
    
    private Long id;
    
    @NotNull(message = "Student ID is required")
    private Long studentId;
    
    private String studentName;
    private String studentEmail;
    private String studentPhoneNumber;
    private String identityDocumentType;
    private String studentIdNumber;
    private String schoolName;
    private String gradeLevel;
    private String province;
    private String residentialAddress;
    private String guardianName;
    private String guardianPhone;
    
    private Long institutionId;
    
    private String institutionName;

    private List<Long> institutionPreferenceIds;
    private List<String> institutionPreferences;
    private List<Long> coursePreferenceIds;
    private List<String> coursePreferences;
    private List<Long> bursaryPreferenceIds;
    private List<String> bursaryPreferences;
    private List<StudentSubjectMark> subjectMarks;
    private String otherBursaries;

    @NotNull(message = "Service type is required")
    private ApplicationRequest.ServiceType serviceType;

    private String targetInstitution;
    private BigDecimal assistanceFee;
    
    private ApplicationRequest.RequestStatus status;
    
    private String courseChoice1;
    private String courseChoice2;
    private String courseChoice3;
    
    private String studentNotes;
    private String adminNotes;
    
    private Boolean documentsUploaded;
    private Boolean paymentReceived;
    
    private String adminAssigned;
    private String referenceNumber;
    
    private LocalDateTime submittedToUniversityAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
