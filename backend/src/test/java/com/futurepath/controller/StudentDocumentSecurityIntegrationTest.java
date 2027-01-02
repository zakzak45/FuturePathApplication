package com.futurepath.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import com.futurepath.service.SessionTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class StudentDocumentSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SessionTokenService sessionTokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @Transactional
    void studentCanUploadAndRetrieveOwnDocumentButCannotReadAnotherProfile() throws Exception {
        TestAccount student = createStudent();
        String pdfContent = "%PDF-1.7 academic record";
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "results.pdf",
                "application/pdf",
                pdfContent.getBytes(StandardCharsets.US_ASCII));

        String uploadResponse = mockMvc.perform(multipart("/api/students/{studentId}/documents", student.studentId())
                        .file(file)
                        .param("category", "ACADEMIC_RECORD")
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalFilename").value("results.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode uploadedDocument = objectMapper.readTree(uploadResponse);
        long documentId = uploadedDocument.get("id").asLong();

        mockMvc.perform(get("/api/students/{studentId}/documents", student.studentId())
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(documentId))
                .andExpect(content().string(containsString("results.pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(pdfContent))));

        mockMvc.perform(get("/api/students/{studentId}/documents", student.studentId() + 1)
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/student-documents/{documentId}/download", documentId)
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdfContent.getBytes(StandardCharsets.US_ASCII)));

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/students/{studentId}/documents", student.studentId())
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void adminCanReviewStudentDocumentsAndUnauthenticatedRequestsAreRejected() throws Exception {
        TestAccount student = createStudent();
        String pdfContent = "%PDF-1.7 " + "x".repeat(1024);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "school-record.pdf",
                "application/pdf",
                pdfContent.getBytes(StandardCharsets.US_ASCII));
        String uploadResponse = mockMvc.perform(multipart("/api/students/{studentId}/documents", student.studentId())
                        .file(file)
                        .param("category", "SUPPORTING_DOCUMENT")
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long documentId = objectMapper.readTree(uploadResponse).get("id").asLong();

        User admin = new User();
        admin.setEmail("admin-" + UUID.randomUUID() + "@example.test");
        admin.setPassword(passwordEncoder.encode("test-password"));
        admin.setName("FuturePath Admin");
        admin.setRole(User.UserRole.ADMIN);
        admin.setIsActive(true);
        admin = userRepository.save(admin);
        String adminToken = sessionTokenService.issue(admin, null).accessToken();

        mockMvc.perform(get("/api/students/{studentId}/documents", student.studentId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/application-requests")
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/student-documents")
                        .header("Authorization", bearer(student.token())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/student-documents")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentName").value("Test Student"))
                .andExpect(jsonPath("$[0].originalFilename").value("school-record.pdf"));

        mockMvc.perform(get("/api/students/{studentId}/documents", student.studentId())
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(documentId));

        mockMvc.perform(get("/api/student-documents/{documentId}/download", documentId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdfContent.getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    @Transactional
    void authenticatedStudentWithoutAProfileCanBrowseDirectoryButCannotManageCycles() throws Exception {
        User studentAccount = new User();
        studentAccount.setEmail("directory-" + UUID.randomUUID() + "@example.test");
        studentAccount.setPassword(passwordEncoder.encode("test-password"));
        studentAccount.setName("Directory Student");
        studentAccount.setRole(User.UserRole.STUDENT);
        studentAccount.setIsActive(true);
        studentAccount = userRepository.save(studentAccount);
        String studentToken = sessionTokenService.issue(studentAccount, null).accessToken();

        mockMvc.perform(get("/api/institutions/directory")
                        .header("Authorization", bearer(studentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(greaterThan(0)));

        mockMvc.perform(get("/api/institutions/nsfas")
                        .header("Authorization", bearer(studentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationPortalUrl").value("https://my.nsfas.org.za/"))
                .andExpect(jsonPath("$.unannouncedIntakeYear").value(2028));

        mockMvc.perform(get("/api/institutions/directory"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/admin/application-cycles")
                        .header("Authorization", bearer(studentToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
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
