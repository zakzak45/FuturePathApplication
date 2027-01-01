package com.futurepath.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "institutions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Institution {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotBlank(message = "Institution name is required")
    @Column(nullable = false, unique = true)
    private String name;
    
    @Column(nullable = false, unique = true, length = 20)
    private String code; // E.g., "UJ", "UKZN", "TUT"
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InstitutionType type;

    @Column(name = "official_admissions_url", length = 1000)
    private String officialAdmissionsUrl;

    @Column(name = "province", length = 40)
    private String province;

    @Column(name = "website_url", length = 1000)
    private String websiteUrl;

    @Column(name = "registration_source_url", length = 1000)
    private String registrationSourceUrl;

    @Column(name = "registration_verified", nullable = false)
    private boolean registrationVerified;

    @Column(name = "application_url", length = 1000)
    private String applicationUrl;
    
    public enum InstitutionType {
        UNIVERSITY,
        UNIVERSITY_OF_TECHNOLOGY,
        TVET_COLLEGE,
        PUBLIC_TVET_COLLEGE,
        PRIVATE_HIGHER_EDUCATION_INSTITUTION,
        PRIVATE_COLLEGE,
        CAO
    }
}
