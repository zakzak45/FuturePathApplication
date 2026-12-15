package com.futurepath.dto;

import com.futurepath.entity.StudentDocument.DocumentCategory;

import java.time.LocalDateTime;

public record AdminStudentDocumentDTO(
        Long id,
        Long studentId,
        String studentName,
        String studentEmail,
        DocumentCategory category,
        String originalFilename,
        long sizeBytes,
        LocalDateTime uploadedAt) {}
