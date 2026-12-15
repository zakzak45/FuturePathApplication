package com.futurepath.service;

import com.futurepath.entity.*;
import com.futurepath.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
class AdmissionsCatalogPersistenceTest {
    @Autowired
    private InstitutionRepository institutionRepository;

    @Autowired
    private InstitutionCourseRepository courseRepository;

    @Autowired
    private BursaryRepository bursaryRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ApplicationRequestRepository requestRepository;

    @Test
    void persistsInstitutionRulesCourseRequirementsAndRequestPreferences() {
        Institution institution = new Institution();
        institution.setName("Test University");
        institution.setCode("TEST");
        institution.setType(Institution.InstitutionType.UNIVERSITY);
        institution.setApsSubjectsToCount(6);
        institution.setLifeOrientationCounts(false);
        institution.setApsMarkBands(List.of(
                new ApsMarkBand(0, 49, 1),
                new ApsMarkBand(50, 100, 2)));
        institution = institutionRepository.saveAndFlush(institution);

        InstitutionCourse course = new InstitutionCourse();
        course.setName("Computer Science");
        course.setMinimumAps(30);
        course.setInstitution(institution);
        course.setSubjectRequirements(List.of(new CourseSubjectRequirement("Mathematics", 60)));
        course = courseRepository.saveAndFlush(course);

        Bursary bursary = new Bursary();
        bursary.setName("Future Fund");
        bursary = bursaryRepository.saveAndFlush(bursary);

        Student student = new Student();
        student.setFirstName("Test");
        student.setLastName("Student");
        student.setIdNumber("TEST-ID-1");
        student.setPhoneNumber("0000000000");
        student.setEmail("test@example.com");
        student = studentRepository.saveAndFlush(student);

        ApplicationRequest request = new ApplicationRequest();
        request.setStudent(student);
        request.setInstitution(institution);
        request.setInstitutionPreferences(List.of(institution));
        request.setCoursePreferences(List.of(course));
        request.setBursaryPreferences(List.of(bursary));
        request.setSubjectMarks(List.of(new StudentSubjectMark("Mathematics", 82, false)));
        request.setOtherBursaries("Community scholarship");
        request.setCourseChoice1(course.getName());
        requestRepository.saveAndFlush(request);

        ApplicationRequest loaded = requestRepository.findById(request.getId()).orElseThrow();
        assertEquals(1, loaded.getInstitutionPreferences().size());
        assertEquals(course.getName(), loaded.getCoursePreferences().get(0).getName());
        assertEquals(bursary.getName(), loaded.getBursaryPreferences().get(0).getName());
        assertEquals(2, loaded.getInstitution().getApsMarkBands().get(1).getPoints());
        assertEquals(60, loaded.getCoursePreferences().get(0).getSubjectRequirements().get(0).getMinimumMark());
        assertEquals(82, loaded.getSubjectMarks().get(0).getMark());
    }
}
