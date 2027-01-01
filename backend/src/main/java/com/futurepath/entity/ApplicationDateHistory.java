package com.futurepath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** Audit row for every change to an application cycle. Old values are never lost. */
@Entity
@Table(name = "application_date_history", indexes = {
        @Index(name = "idx_application_date_history_cycle", columnList = "cycle_id, changed_at")
})
public class ApplicationDateHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cycle_id", nullable = false)
    private Long cycleId;

    @Column(name = "institution_id", nullable = false)
    private Long institutionId;

    @Column(name = "changed_by_user_id")
    private Long changedByUserId;

    @Column(name = "previous_opening_date")
    private LocalDate previousOpeningDate;

    @Column(name = "previous_closing_date")
    private LocalDate previousClosingDate;

    @Column(name = "previous_closing_time")
    private LocalTime previousClosingTime;

    @Column(name = "previous_classification", length = 20)
    private String previousClassification;

    @Column(name = "previous_verification_status", length = 20)
    private String previousVerificationStatus;

    @Column(name = "new_opening_date")
    private LocalDate newOpeningDate;

    @Column(name = "new_closing_date")
    private LocalDate newClosingDate;

    @Column(name = "new_closing_time")
    private LocalTime newClosingTime;

    @Column(name = "new_classification", length = 20)
    private String newClassification;

    @Column(name = "new_verification_status", length = 20)
    private String newVerificationStatus;

    @Column(name = "reason", length = 1000)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCycleId() { return cycleId; }
    public void setCycleId(Long cycleId) { this.cycleId = cycleId; }
    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public Long getChangedByUserId() { return changedByUserId; }
    public void setChangedByUserId(Long changedByUserId) { this.changedByUserId = changedByUserId; }
    public LocalDate getPreviousOpeningDate() { return previousOpeningDate; }
    public void setPreviousOpeningDate(LocalDate previousOpeningDate) { this.previousOpeningDate = previousOpeningDate; }
    public LocalDate getPreviousClosingDate() { return previousClosingDate; }
    public void setPreviousClosingDate(LocalDate previousClosingDate) { this.previousClosingDate = previousClosingDate; }
    public LocalTime getPreviousClosingTime() { return previousClosingTime; }
    public void setPreviousClosingTime(LocalTime previousClosingTime) { this.previousClosingTime = previousClosingTime; }
    public String getPreviousClassification() { return previousClassification; }
    public void setPreviousClassification(String previousClassification) { this.previousClassification = previousClassification; }
    public String getPreviousVerificationStatus() { return previousVerificationStatus; }
    public void setPreviousVerificationStatus(String previousVerificationStatus) { this.previousVerificationStatus = previousVerificationStatus; }
    public LocalDate getNewOpeningDate() { return newOpeningDate; }
    public void setNewOpeningDate(LocalDate newOpeningDate) { this.newOpeningDate = newOpeningDate; }
    public LocalDate getNewClosingDate() { return newClosingDate; }
    public void setNewClosingDate(LocalDate newClosingDate) { this.newClosingDate = newClosingDate; }
    public LocalTime getNewClosingTime() { return newClosingTime; }
    public void setNewClosingTime(LocalTime newClosingTime) { this.newClosingTime = newClosingTime; }
    public String getNewClassification() { return newClassification; }
    public void setNewClassification(String newClassification) { this.newClassification = newClassification; }
    public String getNewVerificationStatus() { return newVerificationStatus; }
    public void setNewVerificationStatus(String newVerificationStatus) { this.newVerificationStatus = newVerificationStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getChangedAt() { return changedAt; }
    public void setChangedAt(Instant changedAt) { this.changedAt = changedAt; }
}
