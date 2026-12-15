package com.futurepath.dto;

import com.futurepath.entity.StudentDocument.DocumentCategory;

import java.time.LocalDateTime;

public record StudentDocumentDTO(
        Long id,
        DocumentCategory category,
        String originalFilename,
        String contentType,
        long sizeBytes,
        LocalDateTime uploadedAt) {}
