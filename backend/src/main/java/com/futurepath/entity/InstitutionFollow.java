package com.futurepath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A user follows an institution for official application notifications.
 * Consent time is stored. The raw unsubscribe token is never stored, only its hash.
 */
@Entity
@Table(name = "institution_follows", indexes = {
        @Index(name = "idx_institution_follow_institution", columnList = "institution_id")
})
public class InstitutionFollow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "institution_id", nullable = false)
    private Long institutionId;

    @Column(name = "school_open_notifications", nullable = false)
    private boolean schoolOpenNotifications = true;

    @Column(name = "closing_reminders", nullable = false)
    private boolean closingReminders = true;

    @Column(name = "consent_at", nullable = false)
    private Instant consentAt;

    @Column(name = "unsubscribed_at")
    private Instant unsubscribedAt;

    @Column(name = "unsubscribe_token", nullable = false, unique = true, length = 128)
    private String unsubscribeToken;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public boolean isSchoolOpenNotifications() { return schoolOpenNotifications; }
    public void setSchoolOpenNotifications(boolean schoolOpenNotifications) { this.schoolOpenNotifications = schoolOpenNotifications; }
    public boolean isClosingReminders() { return closingReminders; }
    public void setClosingReminders(boolean closingReminders) { this.closingReminders = closingReminders; }
    public Instant getConsentAt() { return consentAt; }
    public void setConsentAt(Instant consentAt) { this.consentAt = consentAt; }
    public Instant getUnsubscribedAt() { return unsubscribedAt; }
    public void setUnsubscribedAt(Instant unsubscribedAt) { this.unsubscribedAt = unsubscribedAt; }
    public String getUnsubscribeToken() { return unsubscribeToken; }
    public void setUnsubscribeToken(String unsubscribeToken) { this.unsubscribeToken = unsubscribeToken; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
