package com.futurepath.controller;

import com.futurepath.entity.Institution;
import com.futurepath.dto.InstitutionDTO;
import com.futurepath.service.InstitutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/institutions")
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class InstitutionController {
    
    private final InstitutionService institutionService;

    @GetMapping("/type/{type}")
    public ResponseEntity<List<InstitutionDTO>> getInstitutionsByType(@PathVariable Institution.InstitutionType type) {
        return ResponseEntity.ok(institutionService.getInstitutionsByType(type));
    }
}
