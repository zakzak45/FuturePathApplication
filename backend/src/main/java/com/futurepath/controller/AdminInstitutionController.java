package com.futurepath.controller;

import com.futurepath.dto.InstitutionAdminRequest;
import com.futurepath.dto.InstitutionCycleDTO;
import com.futurepath.dto.InstitutionCycleRequest;
import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.InstitutionApplicationCycleHistory;
import com.futurepath.entity.InstitutionChangeHistory;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.InstitutionAdminService;
import com.futurepath.service.InstitutionCycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminInstitutionController {

    private final InstitutionAdminService institutionAdminService;
    private final InstitutionCycleService cycleService;

    @PostMapping("/institutions")
    public ResponseEntity<InstitutionDTO> createInstitution(
            @Valid @RequestBody InstitutionAdminRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(institutionAdminService.create(request, actor.userId()));
    }

    @PutMapping("/institutions/{id}")
    public ResponseEntity<InstitutionDTO> updateInstitution(
            @PathVariable Long id, @Valid @RequestBody InstitutionAdminRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(institutionAdminService.update(id, request, actor.userId()));
    }

    @GetMapping("/institutions/{id}/history")
    public ResponseEntity<List<InstitutionChangeHistory>> getInstitutionHistory(@PathVariable Long id) {
        return ResponseEntity.ok(institutionAdminService.getHistory(id));
    }

    @GetMapping("/application-cycles")
    public ResponseEntity<List<InstitutionCycleDTO>> getCycles(
            @RequestParam(defaultValue = "false") boolean archived) {
        return ResponseEntity.ok(cycleService.getAdminCycles(archived));
    }

    @PostMapping("/application-cycles")
    public ResponseEntity<InstitutionCycleDTO> createCycle(
            @Valid @RequestBody InstitutionCycleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cycleService.create(request, actor.userId()));
    }

    @PutMapping("/application-cycles/{id}")
    public ResponseEntity<InstitutionCycleDTO> updateCycle(
            @PathVariable Long id,
            @Valid @RequestBody InstitutionCycleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(cycleService.update(id, request, actor.userId()));
    }

    @DeleteMapping("/application-cycles/{id}")
    public ResponseEntity<Void> archiveCycle(
            @PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser actor) {
        cycleService.archive(id, actor.userId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/application-cycles/{id}/history")
    public ResponseEntity<List<InstitutionApplicationCycleHistory>> getCycleHistory(@PathVariable Long id) {
        return ResponseEntity.ok(cycleService.getHistory(id));
    }
}
