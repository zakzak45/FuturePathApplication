package com.futurepath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * History record of one automated or manual check of application dates.
 * Reliable existing data is never overwritten by an uncertain check, so the
 * history keeps both applied and rejected results.
 */
@Entity
@Table(name = "application_date_sources", indexes = {
        @Index(name = "idx_application_date_sources_institution", columnList = "institution_id"),
        @Index(name = "idx_application_date_sources_checked", columnList = "checked_at")
})
@Getter
@Setter
@NoArgsConstructor
public class ApplicationDateSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "institution_id", nullable = false)
    private Long institutionId;

    @Column(name = "course_id")
    private Long courseId;

    @Column(name = "source_url", nullable = false, length = 1000)
    private String sourceUrl;

    @Column(name = "source_type", nullable = false, length = 40)
    private String sourceType;

    @Column(name = "discovery_status", nullable = false, length = 40)
    private String discoveryStatus;

    @Column(name = "academic_year")
    private Integer academicYear;

    @Column(name = "opening_date")
    private LocalDate openingDate;

    @Column(name = "closing_date")
    private LocalDate closingDate;

    @Column(name = "closing_time")
    private LocalTime closingTime;

    @Column(name = "message", length = 1000)
    private String message;

    @Column(name = "applied", nullable = false)
    private boolean applied;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;
}
