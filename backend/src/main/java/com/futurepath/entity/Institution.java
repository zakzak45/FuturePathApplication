package com.futurepath.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "institutions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Institution {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotBlank(message = "Institution name is required")
    @Column(nullable = false, unique = true)
    private String name;
    
    @Column(nullable = false, length = 20)
    private String code; // E.g., "UJ", "UKZN", "TUT"
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InstitutionType type;
    
    public enum InstitutionType {
        UNIVERSITY,
        TVET_COLLEGE,
        CAO
    }
}
