package com.futurepath.entity;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StudentSubjectMark {
    private String subjectName;
    private Integer mark;
    private Boolean lifeOrientation;
}
