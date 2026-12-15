package com.futurepath.controller;

import com.futurepath.dto.InstitutionCourseDTO;
import com.futurepath.service.InstitutionCourseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class InstitutionCourseController {
    private final InstitutionCourseService courseService;

    @GetMapping
    public ResponseEntity<List<InstitutionCourseDTO>> getAllCourses() {
        return ResponseEntity.ok(courseService.getAllCourses());
    }

    @GetMapping("/institution/{institutionId}")
    public ResponseEntity<List<InstitutionCourseDTO>> getCoursesByInstitution(@PathVariable Long institutionId) {
        return ResponseEntity.ok(courseService.getCoursesByInstitution(institutionId));
    }

    @PostMapping
    public ResponseEntity<InstitutionCourseDTO> createCourse(@RequestBody InstitutionCourseDTO dto) {
        return ResponseEntity.ok(courseService.saveCourse(null, dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<InstitutionCourseDTO> updateCourse(
            @PathVariable Long id, @RequestBody InstitutionCourseDTO dto) {
        return ResponseEntity.ok(courseService.saveCourse(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCourse(@PathVariable Long id) {
        courseService.deleteCourse(id);
        return ResponseEntity.noContent().build();
    }
}
