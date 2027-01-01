package com.futurepath.controller;

import com.futurepath.dto.InstitutionDTO;
import com.futurepath.entity.Institution;
import com.futurepath.service.InstitutionRegistryImportService;
import com.futurepath.service.InstitutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Admin institution management. Reuses the existing InstitutionService.
 * Institution writes are already restricted to ADMIN in SecurityConfig.
 */
@RestController
@RequestMapping("/api/admin/institutions")
@RequiredArgsConstructor
public class AdminInstitutionController {

    private final InstitutionService institutionService;
    private final InstitutionRegistryImportService registryImportService;
    private final com.futurepath.repository.InstitutionApplicationCycleRepository cycleRepository;
    private final com.futurepath.repository.InstitutionRepository institutionRepository;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> list() {
        List<Map<String, Object>> rows = institutionService.getAllInstitutions().stream()
                .map(institution -> {
                    Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("id", institution.getId());
                    row.put("name", institution.getName());
                    row.put("code", institution.getCode());
                    row.put("type", institution.getType() == null ? null : institution.getType().name());
                    row.put("province", institution.getProvince());
                    row.put("websiteUrl", institution.getWebsiteUrl());
                    row.put("officialAdmissionsUrl", institution.getOfficialAdmissionsUrl());
                    row.put("registrationVerified", institution.isRegistrationVerified());
                    row.put("cycleCount", cycleRepository.countByInstitutionId(institution.getId()));
                    return row;
                })
                .toList();
        return ResponseEntity.ok(rows);
    }

    @PostMapping("/import-registry")
    public ResponseEntity<Map<String, Object>> importRegistry() {
        return ResponseEntity.ok(registryImportService.importRegistry());
    }
}
