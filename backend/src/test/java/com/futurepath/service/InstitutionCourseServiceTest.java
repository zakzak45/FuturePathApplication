package com.futurepath.service;

import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.repository.InstitutionCourseRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstitutionCourseServiceTest {

    @Test
    void retainsCourseApplicationLinkInReadOnlyLookup() {
        Institution institution = new Institution();
        institution.setId(2L);
        institution.setName("Future University");
        InstitutionCourse course = new InstitutionCourse();
        course.setId(3L);
        course.setInstitution(institution);
        course.setName("Computer Science");
        course.setApplicationUrl("https://example.test/apply/computer-science");

        InstitutionCourseRepository repository = mock(InstitutionCourseRepository.class);
        when(repository.findAllWithInstitution()).thenReturn(List.of(course));

        var result = new InstitutionCourseService(repository).getAllCourses().getFirst();

        assertEquals("Future University", result.getInstitutionName());
        assertEquals("https://example.test/apply/computer-science", result.getApplicationUrl());
    }
}
