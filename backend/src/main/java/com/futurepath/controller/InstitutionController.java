package com.futurepath.controller;

import com.futurepath.entity.Institution;
import com.futurepath.dto.InstitutionDTO;
import com.futurepath.dto.InstitutionDirectoryResponse;
import com.futurepath.dto.InstitutionCycleDTO;
import com.futurepath.dto.NsfasDirectoryDTO;
import com.futurepath.service.InstitutionCycleService;
import com.futurepath.service.InstitutionDirectoryService;
import com.futurepath.service.InstitutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/institutions")
@RequiredArgsConstructor
public class InstitutionController {

    private final InstitutionService institutionService;
    private final InstitutionDirectoryService directoryService;
    private final InstitutionCycleService cycleService;

    @GetMapping
    public ResponseEntity<List<InstitutionDTO>> getAllInstitutions() {
        return ResponseEntity.ok(institutionService.getAllInstitutions());
    }

    @GetMapping("/directory")
    public ResponseEntity<InstitutionDirectoryResponse> getDirectory(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Institution.InstitutionType type,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer intakeYear,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(directoryService.search(q, type, province, status, intakeYear, page, size));
    }

    @GetMapping("/nsfas")
    public ResponseEntity<NsfasDirectoryDTO> getNsfasCycles() {
        return ResponseEntity.ok(cycleService.getNsfasDirectory());
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<List<InstitutionDTO>> getInstitutionsByType(@PathVariable Institution.InstitutionType type) {
        return ResponseEntity.ok(institutionService.getInstitutionsByType(type));
    }
}
