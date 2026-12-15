package com.futurepath.controller;

import com.futurepath.dto.BursaryDTO;
import com.futurepath.service.BursaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bursaries")
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class BursaryController {
    private final BursaryService bursaryService;

    @GetMapping
    public ResponseEntity<List<BursaryDTO>> getAllBursaries() {
        return ResponseEntity.ok(bursaryService.getAllBursaries());
    }

    @PostMapping
    public ResponseEntity<BursaryDTO> createBursary(@RequestBody BursaryDTO dto) {
        return ResponseEntity.ok(bursaryService.createBursary(dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBursary(@PathVariable Long id) {
        bursaryService.deleteBursary(id);
        return ResponseEntity.noContent().build();
    }
}
