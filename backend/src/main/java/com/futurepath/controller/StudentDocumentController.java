package com.futurepath.controller;

import com.futurepath.dto.AdminStudentDocumentDTO;
import com.futurepath.dto.StudentDocumentDTO;
import com.futurepath.entity.StudentDocument.DocumentCategory;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.StudentDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class StudentDocumentController {

    private final StudentDocumentService documentService;

    @GetMapping("/api/student-documents")
    public ResponseEntity<List<AdminStudentDocumentDTO>> listAllForAdmin(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(documentService.listAllForAdmin(actor));
    }

    @GetMapping("/api/students/{studentId}/documents")
    public ResponseEntity<List<StudentDocumentDTO>> listForStudent(
            @PathVariable Long studentId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(documentService.listForStudent(studentId, actor));
    }

    @PostMapping(
            path = "/api/students/{studentId}/documents",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentDocumentDTO> upload(
            @PathVariable Long studentId,
            @RequestParam("category") DocumentCategory category,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(201).body(documentService.upload(studentId, category, file, actor));
    }

    @GetMapping("/api/student-documents/{documentId}/download")
    public ResponseEntity<ByteArrayResource> download(
            @PathVariable Long documentId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        StudentDocumentService.DocumentDownload document = documentService.download(documentId, actor);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(document.filename(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(document.content()));
    }
}
