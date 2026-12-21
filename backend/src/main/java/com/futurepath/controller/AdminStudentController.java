package com.futurepath.controller;

import com.futurepath.dto.StudentDTO;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.AccessControlService;
import com.futurepath.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/students")
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class AdminStudentController {

    private final StudentService studentService;
    private final AccessControlService accessControlService;

    @GetMapping
    public ResponseEntity<List<StudentDTO>> getAllStudents(@AuthenticationPrincipal AuthenticatedUser actor) {
        accessControlService.requireAdmin(actor);
        return ResponseEntity.ok(studentService.getAllStudents());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStudent(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser actor) {
        accessControlService.requireAdmin(actor);
        studentService.deleteStudent(id);
        return ResponseEntity.noContent().build();
    }
}