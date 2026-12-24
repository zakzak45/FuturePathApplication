package com.futurepath.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "institution_courses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionCourse {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private Integer minimumAps;

    @Column(name = "official_source_url", length = 1000)
    private String officialSourceUrl;

    @Column(name = "requirements_verified", nullable = false)
    private boolean requirementsVerified;

    @Column(name = "requirements_source_checked_at")
    private Instant requirementsSourceCheckedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ElementCollection
    @CollectionTable(name = "course_subject_requirements", joinColumns = @JoinColumn(name = "course_id"))
    @OrderBy("subjectName ASC")
    private List<CourseSubjectRequirement> subjectRequirements = new ArrayList<>();
}
