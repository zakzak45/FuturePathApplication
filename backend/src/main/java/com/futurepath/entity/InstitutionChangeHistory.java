package com.futurepath.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "institution_change_history")
@Getter
@Setter
@NoArgsConstructor
public class InstitutionChangeHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "institution_id", nullable = false)
    private Long institutionId;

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
