package com.futurepath.controller;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.ApplicationRequest;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.AccessControlService;
import com.futurepath.service.ApplicationRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/application-requests")
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class ApplicationRequestController {
    
    private final ApplicationRequestService requestService;
    private final AccessControlService accessControlService;
    
    @GetMapping
    public ResponseEntity<List<ApplicationRequestDTO>> getAllRequests() {
        return ResponseEntity.ok(requestService.getAllRequests());
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApplicationRequestDTO> getRequestById(@PathVariable Long id) {
        return ResponseEntity.ok(requestService.getRequestById(id));
    }
    
    @GetMapping("/student/{studentId}")
    public ResponseEntity<List<ApplicationRequestDTO>> getRequestsByStudentId(
            @PathVariable Long studentId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        accessControlService.requireStudentOwnerOrAdmin(studentId, actor);
        return ResponseEntity.ok(requestService.getRequestsByStudentId(studentId));
    }
    
    @GetMapping("/status/{status}")
    public ResponseEntity<List<ApplicationRequestDTO>> getRequestsByStatus(@PathVariable ApplicationRequest.RequestStatus status) {
        return ResponseEntity.ok(requestService.getRequestsByStatus(status));
    }
    
    @GetMapping("/pending-payments")
    public ResponseEntity<List<ApplicationRequestDTO>> getPendingPayments() {
        return ResponseEntity.ok(requestService.getPendingPayments());
    }
    
    @PostMapping
    public ResponseEntity<ApplicationRequestDTO> createRequest(
            @Valid @RequestBody ApplicationRequestDTO dto,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        accessControlService.requireStudentOwner(dto.getStudentId(), actor);
        ApplicationRequestDTO created = requestService.createRequest(dto);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }
    
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApplicationRequestDTO> updateStatus(
            @PathVariable Long id,
            @RequestParam ApplicationRequest.RequestStatus status,
            @RequestParam(required = false) String adminNotes) {
        return ResponseEntity.ok(requestService.updateRequestStatus(id, status, adminNotes));
    }

    @PatchMapping("/{id}/message")
    public ResponseEntity<Void> sendStudentUpdate(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        requestService.sendStudentUpdate(id, body.get("message"));
        return ResponseEntity.noContent().build();
    }
    
    @PatchMapping("/{id}/assign-admin")
    public ResponseEntity<ApplicationRequestDTO> assignAdmin(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String adminName = body.get("adminName");
        return ResponseEntity.ok(requestService.assignAdmin(id, adminName));
    }
    
    @PatchMapping("/{id}/payment")
    public ResponseEntity<ApplicationRequestDTO> updatePaymentStatus(
            @PathVariable Long id,
            @RequestParam Boolean received) {
        return ResponseEntity.ok(requestService.updatePaymentStatus(id, received));
    }
    
    @PatchMapping("/{id}/documents")
    public ResponseEntity<ApplicationRequestDTO> updateDocumentStatus(
            @PathVariable Long id,
            @RequestParam Boolean uploaded) {
        return ResponseEntity.ok(requestService.updateDocumentStatus(id, uploaded));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRequest(@PathVariable Long id) {
        requestService.deleteRequest(id);
        return ResponseEntity.noContent().build();
    }
}
