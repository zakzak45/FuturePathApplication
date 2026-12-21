package com.futurepath.repository;

import com.futurepath.entity.StudentDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentDocumentRepository extends JpaRepository<StudentDocument, Long> {

    List<StudentDocument> findByStudent_IdOrderByUploadedAtDesc(Long studentId);

    List<StudentDocument> findAllByOrderByUploadedAtDesc();

    void deleteByStudent_Id(Long studentId);
}
