package com.futurepath.service;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Bursary;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.Student;
import com.futurepath.entity.StudentSubjectMark;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.BursaryRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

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

    @Mock
    private BursaryRepository bursaryRepository;

    @InjectMocks
    private ApplicationRequestService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "universityPrice", 50);
        ReflectionTestUtils.setField(service, "tvetPrice", 40);
        ReflectionTestUtils.setField(service, "nsfasPrice", 40);
        ReflectionTestUtils.setField(service, "caoPrice", 60);
    }

    @Test
    void createsNsfasRequestWithoutInstitutionAndUsesConfiguredServiceFee() {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-1");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.NSFAS_GUIDANCE);

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(ApplicationRequest.ServiceType.NSFAS_GUIDANCE, created.getServiceType());
        assertEquals(40, created.getAssistanceFee().intValue());
        assertNull(created.getInstitutionId());
        verify(institutionRepository, never()).findById(any());
    }

    @Test
    void rejectsInstitutionTypeThatDoesNotMatchTheRequestedService() {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-2");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setInstitutionId(3L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setCourseChoice1("Computer Science");

        com.futurepath.entity.Institution cao = new com.futurepath.entity.Institution();
        cao.setType(com.futurepath.entity.Institution.InstitutionType.CAO);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(cao));

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void storesSelectedInstitutionsCoursesAndBursariesOnTheRequest() {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-3");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));

        Institution first = new Institution();
        first.setId(3L);
        first.setName("First University");
        first.setType(Institution.InstitutionType.UNIVERSITY);
        Institution second = new Institution();
        second.setId(4L);
        second.setName("Second University");
        second.setType(Institution.InstitutionType.UNIVERSITY);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(first));
        when(institutionRepository.findAllById(java.util.List.of(3L, 4L))).thenReturn(java.util.List.of(first, second));

        InstitutionCourse course = new InstitutionCourse();
        course.setId(20L);
        course.setName("Computer Science");
        course.setInstitution(second);
        when(courseRepository.findAllById(java.util.List.of(20L))).thenReturn(java.util.List.of(course));

        Bursary bursary = new Bursary();
        bursary.setId(30L);
        bursary.setName("Future Fund");
        when(bursaryRepository.findAllById(java.util.List.of(30L))).thenReturn(java.util.List.of(bursary));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);
        request.setInstitutionPreferenceIds(java.util.List.of(3L, 4L));
        request.setCoursePreferenceIds(java.util.List.of(20L));
        request.setBursaryPreferenceIds(java.util.List.of(30L));
        request.setOtherBursaries("Community scholarship");
        request.setSubjectMarks(java.util.List.of(new StudentSubjectMark("Mathematics", 82, false)));

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(java.util.List.of("First University", "Second University"), created.getInstitutionPreferences());
        assertEquals(java.util.List.of("Second University — Computer Science"), created.getCoursePreferences());
        assertEquals(java.util.List.of("Future Fund"), created.getBursaryPreferences());
        assertEquals("Community scholarship", created.getOtherBursaries());
        assertEquals(82, created.getSubjectMarks().get(0).getMark());
    }

    @ParameterizedTest
    @EnumSource(value = Institution.InstitutionType.class, names = {
            "UNIVERSITY", "UNIVERSITY_OF_TECHNOLOGY", "PRIVATE_HIGHER_EDUCATION_INSTITUTION"
    })
    void createsUniversityRequestWithoutCourseChoiceForSupportedInstitutionTypes(
            Institution.InstitutionType institutionType) {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-6");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));

        Institution institution = new Institution();
        institution.setId(3L);
        institution.setName("Demo Institution");
        institution.setType(institutionType);
        when(institutionRepository.findById(3L)).thenReturn(Optional.of(institution));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(3L);

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(institutionType, institution.getType());
        assertNull(created.getCourseChoice1());
        assertEquals("Demo Institution", created.getInstitutionName());
    }

    @Test
    void requiresAnExplicitMissingDocumentListForDocumentRequests() {
        ApplicationRequest request = new ApplicationRequest();
        when(requestRepository.findById(42L)).thenReturn(Optional.of(request));

        assertThrows(IllegalArgumentException.class, () -> service.updateRequestStatus(
                42L, ApplicationRequest.RequestStatus.DOCUMENTS_REQUIRED, "  "));
        verify(requestRepository, never()).save(any());
    }

    @Test
    void sendsStudentInformationRequestWithoutChangingRequestStatus() {
        ApplicationRequest request = new ApplicationRequest();
        request.setId(42L);
        request.setStatus(ApplicationRequest.RequestStatus.SUBMITTED);
        when(requestRepository.findById(42L)).thenReturn(Optional.of(request));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.sendStudentUpdate(42L, "Please provide your latest results.");

        assertEquals(ApplicationRequest.RequestStatus.SUBMITTED, request.getStatus());
        assertEquals("Please provide your latest results.", request.getAdminNotes());
        verify(requestRepository).save(request);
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

    @Test
    void rejectsInvalidSubjectMarksSubmittedWithARequest() {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-5");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(ApplicationRequest.ServiceType.NSFAS_GUIDANCE);
        request.setSubjectMarks(java.util.List.of(new StudentSubjectMark("Mathematics", 101, false)));

        assertThrows(IllegalArgumentException.class, () -> service.createRequest(request));
        verify(requestRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "UNIVERSITY_APPLICATION,50,UNIVERSITY",
            "TVET_APPLICATION,40,TVET_COLLEGE",
            "NSFAS_GUIDANCE,40,UNIVERSITY",
            "CAO_APPLICATION,60,CAO"
    })
    void assignsConfiguredFeeForEachSupportedService(
            String serviceName,
            int expectedFee,
            String institutionTypeName) {
        Student student = new Student();
        student.setId(7L);
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setIdNumber("DEMO-4");
        student.setEmail("demo@example.com");
        student.setPhoneNumber("0000000000");
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(requestRepository.save(any(ApplicationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationRequest.ServiceType serviceType = ApplicationRequest.ServiceType.valueOf(serviceName);
        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(7L);
        request.setServiceType(serviceType);
        if (serviceType == ApplicationRequest.ServiceType.TVET_APPLICATION) {
            request.setTargetInstitution("Demo TVET College");
        } else if (serviceType != ApplicationRequest.ServiceType.NSFAS_GUIDANCE) {
            request.setInstitutionId(3L);
            com.futurepath.entity.Institution institution = new com.futurepath.entity.Institution();
            institution.setType(com.futurepath.entity.Institution.InstitutionType.valueOf(institutionTypeName));
            when(institutionRepository.findById(3L)).thenReturn(Optional.of(institution));
        }
        if (serviceType != ApplicationRequest.ServiceType.NSFAS_GUIDANCE) {
            request.setCourseChoice1("Example course");
        }

        ApplicationRequestDTO created = service.createRequest(request);

        assertEquals(expectedFee, created.getAssistanceFee().intValue());
    }
}
