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
        course.setInstitution(second);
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
        assertEquals(List.of("Second University — Computer Science"), created.getCoursePreferences());
    }

    @ParameterizedTest
    @EnumSource(value = Institution.InstitutionType.class, names = {
            "UNIVERSITY", "UNIVERSITY_OF_TECHNOLOGY", "PRIVATE_HIGHER_EDUCATION_INSTITUTION"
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

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(type, institution.getType());
        assertEquals("Demo Institution", created.getInstitutionName());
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
