package com.futurepath.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.service.SessionTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationRequestIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InstitutionRepository institutionRepository;

    @Autowired
    private InstitutionCourseRepository courseRepository;

    @Autowired
    private SessionTokenService sessionTokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @Transactional
    void studentCanSubmitAndRetrieveOwnNsfasGuidanceRequest() throws Exception {
        TestAccount student = createStudent();
        TestAccount otherStudent = createStudent();
        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(student.studentId());
        request.setServiceType(ApplicationRequest.ServiceType.NSFAS_GUIDANCE);
        request.setStudentNotes("Please help me understand the application steps.");

        mockMvc.perform(post("/api/application-requests")
                        .header("Authorization", bearer(student.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serviceType").value("NSFAS_GUIDANCE"));

        mockMvc.perform(get("/api/application-requests/student/{studentId}", student.studentId())
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceType").value("NSFAS_GUIDANCE"))
                .andExpect(jsonPath("$[0].studentNotes").value(request.getStudentNotes()));

        request.setStudentId(otherStudent.studentId());
        mockMvc.perform(post("/api/application-requests")
                        .header("Authorization", bearer(student.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message")
                        .value("You can only submit requests for your own student profile."));
    }

    @Test
    @Transactional
    void persistsThreeCoursePreferencesInSubmittedOrderAndRejectsPrivateInstitutions() throws Exception {
        TestAccount student = createStudent();
        Institution institution = new Institution();
        institution.setName("Test Public University " + UUID.randomUUID());
        institution.setCode(UUID.randomUUID().toString().substring(0, 8));
        institution.setType(Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY);
        Institution savedInstitution = institutionRepository.save(institution);

        List<InstitutionCourse> courses = List.of("First course", "Second course", "Third course").stream()
                .map(name -> {
                    InstitutionCourse course = new InstitutionCourse();
                    course.setName(name);
                    course.setInstitution(savedInstitution);
                    return courseRepository.save(course);
                })
                .toList();

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(student.studentId());
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(savedInstitution.getId());
        request.setInstitutionPreferenceIds(List.of(savedInstitution.getId()));
        request.setCoursePreferenceIds(List.of(
                courses.get(2).getId(), courses.get(0).getId(), courses.get(1).getId()));

        mockMvc.perform(post("/api/application-requests")
                        .header("Authorization", bearer(student.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coursePreferenceIds[0]").value(courses.get(2).getId()))
                .andExpect(jsonPath("$.coursePreferenceIds[1]").value(courses.get(0).getId()))
                .andExpect(jsonPath("$.coursePreferenceIds[2]").value(courses.get(1).getId()));

        mockMvc.perform(get("/api/application-requests/student/{studentId}", student.studentId())
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].coursePreferenceIds[0]").value(courses.get(2).getId()))
                .andExpect(jsonPath("$[0].coursePreferences[0]").value(
                        savedInstitution.getName() + " — " + courses.get(2).getName()));

        Institution privateInstitution = new Institution();
        privateInstitution.setName("Test Private College " + UUID.randomUUID());
        privateInstitution.setCode(UUID.randomUUID().toString().substring(0, 8));
        privateInstitution.setType(Institution.InstitutionType.PRIVATE_COLLEGE);
        privateInstitution = institutionRepository.save(privateInstitution);
        request.setInstitutionId(privateInstitution.getId());
        request.setInstitutionPreferenceIds(List.of(privateInstitution.getId()));
        request.setCoursePreferenceIds(List.of());

        mockMvc.perform(post("/api/application-requests")
                        .header("Authorization", bearer(student.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    void persistsTypedCoursePreferencesInOrderWithoutInstitutionCourseRecords() throws Exception {
        TestAccount student = createStudent();
        Institution institution = new Institution();
        institution.setName("Test Public University " + UUID.randomUUID());
        institution.setCode(UUID.randomUUID().toString().substring(0, 8));
        institution.setType(Institution.InstitutionType.UNIVERSITY);
        Institution savedInstitution = institutionRepository.save(institution);

        ApplicationRequestDTO request = new ApplicationRequestDTO();
        request.setStudentId(student.studentId());
        request.setServiceType(ApplicationRequest.ServiceType.UNIVERSITY_APPLICATION);
        request.setInstitutionId(savedInstitution.getId());
        request.setCourseChoice1("  Computer Science ");
        request.setCourseChoice2("Accounting");
        request.setCourseChoice3("Nursing");

        mockMvc.perform(post("/api/application-requests")
                        .header("Authorization", bearer(student.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseChoice1").value("Computer Science"))
                .andExpect(jsonPath("$.courseChoice2").value("Accounting"))
                .andExpect(jsonPath("$.courseChoice3").value("Nursing"))
                .andExpect(jsonPath("$.coursePreferences[0]").value("Computer Science"))
                .andExpect(jsonPath("$.coursePreferences[1]").value("Accounting"))
                .andExpect(jsonPath("$.coursePreferences[2]").value("Nursing"));

        mockMvc.perform(get("/api/application-requests/student/{studentId}", student.studentId())
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].coursePreferences[0]").value("Computer Science"))
                .andExpect(jsonPath("$[0].coursePreferences[1]").value("Accounting"))
                .andExpect(jsonPath("$[0].coursePreferences[2]").value("Nursing"));

        assertEquals(0L, courseRepository.countByInstitutionId(savedInstitution.getId()));
    }

    private TestAccount createStudent() {
        String unique = UUID.randomUUID().toString();
        Student student = new Student();
        student.setFirstName("Test");
        student.setLastName("Student");
        student.setIdNumber("DOC-" + unique);
        student.setPhoneNumber("0000000000");
        student.setEmail("student-" + unique + "@example.test");
        student = studentRepository.save(student);

        User user = new User();
        user.setEmail(student.getEmail());
        user.setPassword(passwordEncoder.encode("test-password"));
        user.setName("Test Student");
        user.setRole(User.UserRole.STUDENT);
        user.setIsActive(true);
        user = userRepository.save(user);
        String token = sessionTokenService.issue(user, student.getId()).accessToken();
        return new TestAccount(student.getId(), token);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestAccount(Long studentId, String token) {}
}
