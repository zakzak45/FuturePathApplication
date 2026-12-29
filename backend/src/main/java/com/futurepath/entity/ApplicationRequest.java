package com.futurepath.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "application_requests", indexes = {
        @Index(name = "idx_application_requests_student", columnList = "student_id"),
        @Index(name = "idx_application_requests_status", columnList = "status"),
        @Index(name = "idx_application_requests_payment", columnList = "payment_received")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationRequest {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "institution_id")
    private Institution institution;

    @ManyToMany
    @JoinTable(
            name = "application_request_institutions",
            joinColumns = @JoinColumn(name = "request_id"),
            inverseJoinColumns = @JoinColumn(name = "institution_id"))
    private List<Institution> institutionPreferences = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "application_request_courses",
            joinColumns = @JoinColumn(name = "request_id"),
            inverseJoinColumns = @JoinColumn(name = "course_id"))
    private List<InstitutionCourse> coursePreferences = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "application_request_bursaries",
            joinColumns = @JoinColumn(name = "request_id"),
            inverseJoinColumns = @JoinColumn(name = "bursary_id"))
    private List<Bursary> bursaryPreferences = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "application_request_subject_marks", joinColumns = @JoinColumn(name = "request_id"))
    private List<StudentSubjectMark> subjectMarks = new ArrayList<>();

    @Column(name = "other_bursaries", length = 1000)
    private String otherBursaries;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_type", nullable = false)
    private ServiceType serviceType = ServiceType.UNIVERSITY_APPLICATION;

    @Column(name = "target_institution")
    private String targetInstitution;

    @Column(name = "assistance_fee", nullable = false)
    private BigDecimal assistanceFee = BigDecimal.ZERO;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status = RequestStatus.PENDING;
    
    @Column(name = "course_choice_1")
    private String courseChoice1;
    
    @Column(name = "course_choice_2")
    private String courseChoice2;
    
    @Column(name = "course_choice_3")
    private String courseChoice3;
    
    @Column(length = 2000)
    private String studentNotes;
    
    @Column(length = 2000)
    private String adminNotes;
    
    @Column(name = "documents_uploaded")
    private Boolean documentsUploaded = false;
    
    @Column(name = "payment_received")
    private Boolean paymentReceived = false;

    @Column(name = "stripe_session_id", length = 255)
    private String stripeSessionId;
    
    @Column(name = "admin_assigned")
    private String adminAssigned;
    
    @Column(name = "submitted_to_university_at")
    private LocalDateTime submittedToUniversityAt;
    
    @Column(name = "reference_number")
    private String referenceNumber;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (referenceNumber == null || referenceNumber.isBlank()) {
            referenceNumber = generateReferenceNumber();
        }
    }

    private static String generateReferenceNumber() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        java.security.SecureRandom random = new java.security.SecureRandom();
        StringBuilder suffix = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            suffix.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return "FP" + suffix;
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    public enum RequestStatus {
        PENDING,              // Student submitted, waiting for admin review
        DOCUMENTS_REQUIRED,   // Admin needs more documents
        PAYMENT_PENDING,      // Waiting for payment
        IN_PROGRESS,          // Admin is working on it
        SUBMITTED,            // Submitted to university
        COMPLETED,            // Application successful
        REJECTED,             // Application rejected
        CANCELLED             // Student cancelled
    }

    public enum ServiceType {
        UNIVERSITY_APPLICATION,
        TVET_APPLICATION,
        NSFAS_GUIDANCE,
        CAO_APPLICATION
    }
}
