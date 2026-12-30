package com.futurepath.controller;

import com.futurepath.entity.Institution;
import com.futurepath.dto.InstitutionAvailabilityDTO;
import com.futurepath.dto.InstitutionDTO;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.AccessControlService;
import com.futurepath.service.ApplicationAvailabilityService;
import com.futurepath.service.InstitutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/institutions")
@RequiredArgsConstructor
public class InstitutionController {

    private final InstitutionService institutionService;
    private final ApplicationAvailabilityService availabilityService;
    private final AccessControlService accessControlService;

    @GetMapping
    public ResponseEntity<List<InstitutionDTO>> getAllInstitutions() {
        return ResponseEntity.ok(institutionService.getAllInstitutions());
    }

    @PostMapping
    public ResponseEntity<InstitutionDTO> createInstitution(@RequestBody InstitutionDTO dto) {
        return ResponseEntity.ok(institutionService.saveInstitution(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<InstitutionDTO> updateInstitution(
            @PathVariable Long id, @RequestBody InstitutionDTO dto) {
        dto.setId(id);
        return ResponseEntity.ok(institutionService.saveInstitution(dto));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<List<InstitutionDTO>> getInstitutionsByType(@PathVariable Institution.InstitutionType type) {
        return ResponseEntity.ok(institutionService.getInstitutionsByType(type));
    }

    @GetMapping("/available")
    public ResponseEntity<List<InstitutionAvailabilityDTO>> getAvailableInstitutions(
            @RequestParam(required = false) Long studentId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        if (studentId != null) {
            accessControlService.requireStudentOwnerOrAdmin(studentId, actor);
        }
        return ResponseEntity.ok(availabilityService.getAvailable(studentId));
    }

    @GetMapping("/upcoming")
    public ResponseEntity<List<InstitutionAvailabilityDTO>> getUpcomingInstitutions(
            @RequestParam(required = false) Long studentId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        if (studentId != null) {
            accessControlService.requireStudentOwnerOrAdmin(studentId, actor);
        }
        return ResponseEntity.ok(availabilityService.getUpcoming(studentId));
    }
}
