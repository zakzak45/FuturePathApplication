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

}
