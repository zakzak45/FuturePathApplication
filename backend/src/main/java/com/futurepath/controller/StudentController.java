package com.futurepath.controller;

import com.futurepath.dto.StudentDTO;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.AccessControlService;
import com.futurepath.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class StudentController {
    
    private final StudentService studentService;
    private final AccessControlService accessControlService;

    @GetMapping("/{id}")
    public ResponseEntity<StudentDTO> getStudentById(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        accessControlService.requireStudentOwnerOrAdmin(id, actor);
        return ResponseEntity.ok(studentService.getStudentById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<StudentDTO> updateStudent(
            @PathVariable Long id,
            @RequestBody StudentDTO dto,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        accessControlService.requireStudentOwnerOrAdmin(id, actor);
        return ResponseEntity.ok(studentService.updateStudent(id, dto));
    }
}
