package com.futurepath.entity;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentSubjectMark {
    private String subjectName;
    private Integer mark;
    private Boolean lifeOrientation;
}
