package com.futurepath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * One application opportunity for an institution. An institution can have many
 * cycles across academic years, intakes, programmes, faculties and campuses.
 * Records are never deleted: closed cycles stay as history.
 */
@Entity
@Table(name = "institution_application_cycles", indexes = {
        @Index(name = "idx_application_cycle_institution", columnList = "institution_id, academic_year"),
        @Index(name = "idx_application_cycle_closing", columnList = "closing_date"),
        @Index(name = "idx_application_cycle_classification", columnList = "date_classification, verification_status")
})
public class InstitutionApplicationCycle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @Column(name = "academic_year", nullable = false)
    private Integer academicYear;

    @Column(name = "intake", nullable = false, length = 60)
    private String intake = "MAIN";

    @Column(name = "programme_id")
    private Long programmeId;

    @Column(name = "programme_name", length = 300)
    private String programmeName;

    @Column(name = "faculty", length = 200)
    private String faculty;

    @Column(name = "campus", length = 200)
    private String campus;

    @Column(name = "opening_date")
    private LocalDate openingDate;

    @Column(name = "closing_date")
    private LocalDate closingDate;

    @Column(name = "closing_time")
    private LocalTime closingTime;

    @Column(name = "timezone", nullable = false, length = 40)
    private String timezone = "Africa/Johannesburg";

    @Column(name = "source_url", length = 1000)
    private String sourceUrl;

    @Column(name = "application_url", length = 1000)
    private String applicationUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "date_classification", nullable = false, length = 20)
    private DateClassification dateClassification = DateClassification.VERIFIED;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(name = "source_published_at")
    private LocalDate sourcePublishedAt;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_updated_at")
    private Instant lastUpdatedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "superseded_by_id")
    private Long supersededById;

    @Column(name = "scope_key", nullable = false, unique = true, length = 400)
    private String scopeKey;

    public enum DateClassification {
        VERIFIED,
        EXPECTED,
        HISTORICAL,
        /** Legacy or imported dates that have not been checked against an official source. */
        UNVERIFIED
    }

    public enum VerificationStatus {
        VERIFIED,
        UNVERIFIED,
        PENDING
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Institution getInstitution() {
        return institution;
    }

    public void setInstitution(Institution institution) {
        this.institution = institution;
    }

    public Integer getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(Integer academicYear) {
        this.academicYear = academicYear;
    }

    public String getIntake() {
        return intake;
    }

    public void setIntake(String intake) {
        this.intake = intake;
    }

    public Long getProgrammeId() {
        return programmeId;
    }

    public void setProgrammeId(Long programmeId) {
        this.programmeId = programmeId;
    }

    public String getProgrammeName() {
        return programmeName;
    }

    public void setProgrammeName(String programmeName) {
        this.programmeName = programmeName;
    }

    public String getFaculty() {
        return faculty;
    }

    public void setFaculty(String faculty) {
        this.faculty = faculty;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public LocalDate getOpeningDate() {
        return openingDate;
    }

    public void setOpeningDate(LocalDate openingDate) {
        this.openingDate = openingDate;
    }

    public LocalDate getClosingDate() {
        return closingDate;
    }

    public void setClosingDate(LocalDate closingDate) {
        this.closingDate = closingDate;
    }

    public LocalTime getClosingTime() {
        return closingTime;
    }

    public void setClosingTime(LocalTime closingTime) {
        this.closingTime = closingTime;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public String getApplicationUrl() {
        return applicationUrl;
    }

    public void setApplicationUrl(String applicationUrl) {
        this.applicationUrl = applicationUrl;
    }

    public DateClassification getDateClassification() {
        return dateClassification;
    }

    public void setDateClassification(DateClassification dateClassification) {
        this.dateClassification = dateClassification;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public LocalDate getSourcePublishedAt() {
        return sourcePublishedAt;
    }

    public void setSourcePublishedAt(LocalDate sourcePublishedAt) {
        this.sourcePublishedAt = sourcePublishedAt;
    }

    public Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    public void setLastCheckedAt(Instant lastCheckedAt) {
        this.lastCheckedAt = lastCheckedAt;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Long getSupersededById() {
        return supersededById;
    }

    public void setSupersededById(Long supersededById) {
        this.supersededById = supersededById;
    }

    public String getScopeKey() {
        return scopeKey;
    }

    public void setScopeKey(String scopeKey) {
        this.scopeKey = scopeKey;
    }
}
