package com.futurepath.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "institution_application_cycle_history")
@Getter
@Setter
@NoArgsConstructor
public class InstitutionApplicationCycleHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cycle_id", nullable = false)
    private Long cycleId;

    @Column(name = "changed_by_user_id")
    private Long changedByUserId;

    @Column(name = "change_type", nullable = false, length = 20)
    private String changeType;

    @Column(name = "previous_values", columnDefinition = "TEXT")
    private String previousValues;

    @Column(name = "new_values", nullable = false, columnDefinition = "TEXT")
    private String newValues;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;
}
