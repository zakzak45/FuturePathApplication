package com.futurepath.service;

import com.futurepath.dto.StudentDocumentDTO;
import com.futurepath.dto.AdminStudentDocumentDTO;
import com.futurepath.entity.Student;
import com.futurepath.entity.StudentDocument;
import com.futurepath.entity.StudentDocument.DocumentCategory;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.StudentDocumentRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class StudentDocumentService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final StudentDocumentRepository documentRepository;
    private final StudentRepository studentRepository;
    private final AccessControlService accessControlService;

    @Transactional
    public StudentDocumentDTO upload(
            Long studentId,
            DocumentCategory category,
            MultipartFile file,
            AuthenticatedUser actor) {
        accessControlService.requireStudentOwner(studentId, actor);
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "id", studentId));

        if (category == null) {
            throw new IllegalArgumentException("Select a document category");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose a document to upload");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Documents must be 10 MB or smaller");
        }

        String filename = StringUtils.getFilename(StringUtils.cleanPath(file.getOriginalFilename() == null
                ? ""
                : file.getOriginalFilename()));
        if (filename == null || filename.isBlank() || filename.length() > 255) {
            throw new IllegalArgumentException("The document filename is invalid");
        }

        byte[] content = readContent(file);
        String contentType = validateAndGetContentType(filename, content);

        StudentDocument document = new StudentDocument();
        document.setStudent(student);
        document.setCategory(category);
        document.setOriginalFilename(filename);
        document.setContentType(contentType);
        document.setSizeBytes(content.length);
        document.setContent(content);
        document.setUploadedAt(LocalDateTime.now());
        return toDto(documentRepository.save(document));
    }

    @Transactional(readOnly = true)
    public List<StudentDocumentDTO> listForStudent(Long studentId, AuthenticatedUser actor) {
        accessControlService.requireStudentOwnerOrAdmin(studentId, actor);
        if (!studentRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Student", "id", studentId);
        }
        return documentRepository.findByStudent_IdOrderByUploadedAtDesc(studentId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminStudentDocumentDTO> listAllForAdmin(AuthenticatedUser actor) {
        accessControlService.requireAdmin(actor);
        return documentRepository.findAllByOrderByUploadedAtDesc().stream()
                .map(document -> new AdminStudentDocumentDTO(
                        document.getId(),
                        document.getStudent().getId(),
                        document.getStudent().getFirstName() + " " + document.getStudent().getLastName(),
                        document.getStudent().getEmail(),
                        document.getCategory(),
                        document.getOriginalFilename(),
                        document.getSizeBytes(),
                        document.getUploadedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public DocumentDownload download(Long documentId, AuthenticatedUser actor) {
        StudentDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student document", "id", documentId));
        accessControlService.requireStudentOwnerOrAdmin(document.getStudent().getId(), actor);
        return new DocumentDownload(
                document.getOriginalFilename(),
                document.getContentType(),
                document.getContent());
    }

    private byte[] readContent(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new IllegalArgumentException("The selected document could not be read", exception);
        }
    }

    private String validateAndGetContentType(String filename, byte[] content) {
        String lowerFilename = filename.toLowerCase(Locale.ROOT);
        boolean pdf = lowerFilename.endsWith(".pdf")
                && content.length >= 5
                && content[0] == '%'
                && content[1] == 'P'
                && content[2] == 'D'
                && content[3] == 'F'
                && content[4] == '-';
        boolean png = lowerFilename.endsWith(".png")
                && content.length >= PNG_SIGNATURE.length
                && startsWith(content, PNG_SIGNATURE);
        boolean jpeg = (lowerFilename.endsWith(".jpg") || lowerFilename.endsWith(".jpeg"))
                && content.length >= 3
                && (content[0] & 0xFF) == 0xFF
                && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF;

        if (pdf) return "application/pdf";
        if (png) return "image/png";
        if (jpeg) return "image/jpeg";
        throw new IllegalArgumentException("Upload a valid PDF, PNG, or JPEG document");
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        for (int index = 0; index < signature.length; index++) {
            if (content[index] != signature[index]) return false;
        }
        return true;
    }

    private StudentDocumentDTO toDto(StudentDocument document) {
        return new StudentDocumentDTO(
                document.getId(),
                document.getCategory(),
                document.getOriginalFilename(),
                document.getContentType(),
                document.getSizeBytes(),
                document.getUploadedAt());
    }

    public record DocumentDownload(String filename, String contentType, byte[] content) {}
}
