package com.futurepath.service;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.Student;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationRequestServiceTest {

    @Mock
    private ApplicationRequestRepository requestRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private InstitutionRepository institutionRepository;

    @Mock
    private InstitutionCourseRepository courseRepository;

    private ApplicationRequestService service;

    @BeforeEach
    void setUp() {
        service = new ApplicationRequestService(
                requestRepository, studentRepository, institutionRepository, courseRepository, null);
    }

    @Test
    void createsNsfasRequestWithoutInstitutionOrPaymentData() {
        Student student = validStudent();
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.NSFAS_GUIDANCE);

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(ApplicationRequest.ServiceType.NSFAS_GUIDANCE, created.getServiceType());
        assertNull(created.getInstitutionId());
        verify(institutionRepository, never()).findById(any());
    }

    @Test
    void rejectsInstitutionTypeThatDoesNotMatchTheRequestedService() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        Institution cao = new Institution();
        cao.setType(Institution.InstitutionType.CAO);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(cao));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setInstitutionId(3L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void storesSelectedInstitutionsAndCoursesOnTheRequest() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        Institution first = institution(3L, "First University");
        Institution second = institution(4L, "Second University");
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(first));
        when(institutionRepository.findAllById(List.of(3L, 4L))).thenReturn(List.of(first, second));

        InstitutionCourse course = new InstitutionCourse();
        course.setId(20L);
        course.setName("Computer Science");
        course.setInstitution(first);
        when(courseRepository.countByInstitutionId(3L)).thenReturn(1L);
        when(courseRepository.findAllById(List.of(20L))).thenReturn(List.of(course));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setInstitutionPreferenceIds(List.of(3L, 4L));
        request.setCoursePreferenceIds(List.of(20L));

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(List.of("First University", "Second University"), created.getInstitutionPreferences());
        assertEquals(List.of("First University — Computer Science"), created.getCoursePreferences());
    }

    @Test
    void storesTypedCoursePreferencesWithoutCatalogLookup() {
        Student student = validStudent();
        Institution institution = institution(3L, "First University");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(institution));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCourseChoice1("  Computer Science ");
        request.setCourseChoice2("Accounting");
        request.setCourseChoice3("Nursing");

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(List.of("Computer Science", "Accounting", "Nursing"), created.getCoursePreferences());
        assertEquals("Computer Science", created.getCourseChoice1());
        assertEquals("Accounting", created.getCourseChoice2());
        assertEquals("Nursing", created.getCourseChoice3());
        verify(courseRepository, never()).countByInstitutionId(any());
        verify(courseRepository, never()).findAllById(any());
    }

    @Test
    void rejectsDuplicateTypedCoursePreferencesIgnoringCaseAndWhitespace() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        when(institutionRepository.findById(3L))
                .thenReturn(Optional.of(institution(3L, "First University")));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCourseChoice1("Computer Science");
        request.setCourseChoice2(" computer science ");
        request.setCourseChoice3("Accounting");

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void rejectsIncompleteTypedCoursePreferences() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        when(institutionRepository.findById(3L))
                .thenReturn(Optional.of(institution(3L, "First University")));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCourseChoice1("Computer Science");
        request.setCourseChoice3("Accounting");

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = Institution.InstitutionType.class, names = {
            "UNIVERSITY", "UNIVERSITY_OF_TECHNOLOGY"
    })
    void acceptsSupportedUniversityTypes(Institution.InstitutionType type) {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        Institution institution = institution(3L, "Demo Institution");
        institution.setType(type);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(institution));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCourseChoice1("First choice");
        request.setCourseChoice2("Second choice");
        request.setCourseChoice3("Third choice");

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(type, institution.getType());
        assertEquals("Demo Institution", created.getInstitutionName());
    }

    @Test
    void acceptsExplicitlyClassifiedPublicTvetColleges() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        Institution college = institution(3L, "Public TVET College");
        college.setType(Institution.InstitutionType.PUBLIC_TVET_COLLEGE);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(college));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.TVET_APPLICATION);
        request.setInstitutionId(3L);
        request.setCourseChoice1("First choice");
        request.setCourseChoice2("Second choice");
        request.setCourseChoice3("Third choice");

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals("Public TVET College", created.getInstitutionName());
        assertEquals(List.of("Public TVET College"), created.getInstitutionPreferences());
    }

    @ParameterizedTest
    @EnumSource(value = Institution.InstitutionType.class, names = {
            "TVET_COLLEGE", "PRIVATE_COLLEGE", "PRIVATE_HIGHER_EDUCATION_INSTITUTION", "UNIVERSITY"
    })
    void rejectsInstitutionsNotExplicitlyClassifiedAsPublicTvet(
            Institution.InstitutionType type) {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        Institution institution = institution(3L, "Unsupported College");
        institution.setType(type);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(institution));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.TVET_APPLICATION);
        request.setInstitutionId(3L);

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = Institution.InstitutionType.class, names = {
            "PRIVATE_HIGHER_EDUCATION_INSTITUTION", "PRIVATE_COLLEGE", "TVET_COLLEGE", "PUBLIC_TVET_COLLEGE", "CAO"
    })
    void rejectsInstitutionsOutsideTheUniversityServiceTypes(Institution.InstitutionType type) {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        Institution institution = institution(3L, "Unsupported Institution");
        institution.setType(type);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(institution));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void rejectsDuplicateCoursePreferencesBeforeSaving() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        when(institutionRepository.findById(3L))
                .thenReturn(Optional.of(institution(3L, "First University")));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCoursePreferenceIds(List.of(20L, 20L));

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
        verify(courseRepository, never()).findAllById(any());
    }

    @Test
    void rejectsCoursesFromAnotherInstitution() {
        Institution selectedInstitution = institution(3L, "Selected University");
        Institution otherInstitution = institution(4L, "Other University");
        InstitutionCourse course = new InstitutionCourse();
        course.setId(20L);
        course.setName("Computer Science");
        course.setInstitution(otherInstitution);
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(selectedInstitution));
        when(courseRepository.countByInstitutionId(3L)).thenReturn(1L);
        when(courseRepository.findAllById(List.of(20L))).thenReturn(List.of(course));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCoursePreferenceIds(List.of(20L));

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void requiresEveryAvailableCourseWhenFewerThanThreeAreListed() {
        when(studentRepository.findById(7L)).thenReturn(Optional.of(validStudent()));
        when(institutionRepository.findById(3L))
                .thenReturn(Optional.of(institution(3L, "First University")));
        when(courseRepository.countByInstitutionId(3L)).thenReturn(2L);

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setCoursePreferenceIds(List.of(20L));

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void requiresAnExplicitMissingDocumentListForDocumentRequests() {
        when(requestRepository.findById(42L)).thenReturn(Optional.of(new ApplicationRequest()));

        assertThrows(IllegalArgumentException.class, () -> service.updateRequestStatus(
                42L, ApplicationRequest.RequestStatus.DOCUMENTS_REQUIRED, "  "));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void rejectsRequestsWhenRequiredStudentContactDetailsAreMissing() {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.NSFAS_GUIDANCE);

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    private Student validStudent() {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-1");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        return student;
    }

    private Institution institution(Long id, String name) {
        Institution institution = new Institution();
        institution.setId(id);
        institution.setName(name);
        institution.setType(Institution.InstitutionType.UNIVERSITY);
        return institution;
    }
}
