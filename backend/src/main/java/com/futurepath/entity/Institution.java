package com.futurepath.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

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

    @Column(name = "aps_rules_verified", nullable = false)
    private boolean apsRulesVerified;

    @Column(name = "admissions_source_checked_at")
    private java.time.Instant admissionsSourceCheckedAt;

    @Column(name = "admissions_source_status", length = 40)
    private String admissionsSourceStatus = "NOT_CHECKED";

    @Column(name = "admissions_source_message", length = 1000)
    private String admissionsSourceMessage;

    @Column(name = "aps_subjects_to_count")
    private Integer apsSubjectsToCount;

    @Column(name = "life_orientation_counts")
    private Boolean lifeOrientationCounts;

    @Column(name = "application_url", length = 1000)
    private String applicationUrl;

    @Column(name = "application_opening_date")
    private java.time.LocalDate applicationOpeningDate;

    @Column(name = "application_closing_date")
    private java.time.LocalDate applicationClosingDate;

    @Column(name = "application_closing_time")
    private java.time.LocalTime applicationClosingTime;

    @Column(name = "academic_year")
    private Integer academicYear;

    @Column(name = "application_dates_updated_at")
    private java.time.Instant applicationDatesUpdatedAt;

    @Column(name = "application_dates_verified", nullable = false)
    private boolean applicationDatesVerified = true;

    @Column(name = "application_dates_source_url", length = 1000)
    private String applicationDatesSourceUrl;

    @Column(name = "application_dates_verified_at")
    private java.time.Instant applicationDatesVerifiedAt;

    @Column(name = "province", length = 40)
    private String province;

    @Column(name = "website_url", length = 1000)
    private String websiteUrl;

    @Column(name = "registration_source_url", length = 1000)
    private String registrationSourceUrl;

    @Column(name = "registration_verified", nullable = false)
    private boolean registrationVerified;

    @ElementCollection
    @CollectionTable(name = "institution_aps_bands", joinColumns = @JoinColumn(name = "institution_id"))
    @OrderBy("minimumMark ASC")
    private List<ApsMarkBand> apsMarkBands = new ArrayList<>();
    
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
