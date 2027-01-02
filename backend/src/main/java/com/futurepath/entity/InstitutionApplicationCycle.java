package com.futurepath.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "institution_application_cycles")
@Getter
@Setter
@NoArgsConstructor
public class InstitutionApplicationCycle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "institution_id")
    private Institution institution;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 20)
    private OwnerType ownerType;

    @Column(name = "owner_key", nullable = false, length = 40)
    private String ownerKey;

    @Column(name = "application_year", nullable = false)
    private int applicationYear;

    @Column(name = "intake_year", nullable = false)
    private int intakeYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "cycle_type", nullable = false, length = 30)
    private CycleType cycleType;

    @Column(name = "cycle_name", nullable = false, length = 120)
    private String cycleName;

    @Column(name = "opening_date")
    private LocalDate openingDate;

    @Column(name = "closing_date")
    private LocalDate closingDate;

    @Column(name = "official_source_url", length = 1000)
    private String officialSourceUrl;

    @Column(name = "last_verified_at")
    private LocalDate lastVerifiedAt;

    @Column(nullable = false)
    private boolean archived;

    @Column(name = "reminder_days_before", nullable = false, length = 40)
    private String reminderDaysBefore = "14,7,3";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public enum OwnerType {
        INSTITUTION,
        NSFAS
    }

    public enum CycleType {
        MAIN,
        MID_YEAR,
        LATE,
        POSTGRADUATE,
        NSFAS
    }
}
