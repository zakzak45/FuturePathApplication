package com.futurepath.service;

import com.futurepath.entity.Student;
import com.futurepath.entity.StudentDocument;
import com.futurepath.entity.StudentDocument.DocumentCategory;
import com.futurepath.entity.User;
import com.futurepath.exception.AccountAccessException;
import com.futurepath.repository.StudentDocumentRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentDocumentServiceTest {

    @Mock
    private StudentDocumentRepository documentRepository;

    @Mock
    private StudentRepository studentRepository;

    private StudentDocumentService documentService;

    @BeforeEach
    void setUp() {
        documentService = new StudentDocumentService(
                documentRepository,
                studentRepository,
                new AccessControlService());
    }

    @Test
    void storesAcademicRecordAndReturnsOnlySafeDocumentMetadata() {
        Student student = new Student();
        student.setId(7L);
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(documentRepository.save(any(StudentDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        byte[] pdf = "%PDF-1.7 academic record".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "latest-results.pdf", "text/plain", pdf);

        var result = documentService.upload(
                7L,
                DocumentCategory.ACADEMIC_RECORD,
                file,
                studentUser(7L));

        assertEquals(DocumentCategory.ACADEMIC_RECORD, result.category());
        assertEquals("latest-results.pdf", result.originalFilename());
        assertEquals("application/pdf", result.contentType());
        assertEquals(pdf.length, result.sizeBytes());
    }

    @Test
    void rejectsContentThatDoesNotMatchItsFileExtension() {
        Student student = new Student();
        student.setId(7L);
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "results.pdf",
                "application/pdf",
                "not a pdf".getBytes(java.nio.charset.StandardCharsets.US_ASCII));

        assertThrows(IllegalArgumentException.class, () -> documentService.upload(
                7L,
                DocumentCategory.ACADEMIC_RECORD,
                file,
                studentUser(7L)));

        verify(documentRepository, never()).save(any());
    }

    @Test
    void rejectsDocumentsLargerThanTenMegabytes() {
        Student student = new Student();
        student.setId(7L);
        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large-record.pdf",
                "application/pdf",
                new byte[10 * 1024 * 1024 + 1]);

        assertThrows(IllegalArgumentException.class, () -> documentService.upload(
                7L,
                DocumentCategory.ACADEMIC_RECORD,
                file,
                studentUser(7L)));

        verify(documentRepository, never()).save(any());
    }

    @Test
    void preventsStudentsUploadingToAnotherStudentProfile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "results.pdf",
                "application/pdf",
                "%PDF-1.7 record".getBytes(java.nio.charset.StandardCharsets.US_ASCII));

        assertThrows(AccountAccessException.class, () -> documentService.upload(
                7L,
                DocumentCategory.ACADEMIC_RECORD,
                file,
                studentUser(8L)));

        verify(studentRepository, never()).findById(any());
        verify(documentRepository, never()).save(any());
    }

    private AuthenticatedUser studentUser(Long studentId) {
        return new AuthenticatedUser(1L, "student@example.test", User.UserRole.STUDENT, studentId);
    }
}
