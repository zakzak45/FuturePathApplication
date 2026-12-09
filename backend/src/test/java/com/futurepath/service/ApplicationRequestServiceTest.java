package com.futurepath.service;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Student;
import com.futurepath.repository.ApplicationRequestRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
