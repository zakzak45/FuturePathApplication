package com.futurepath.controller;

import com.futurepath.dto.InstitutionFollowDTO;
import com.futurepath.service.InstitutionFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Public unsubscribe endpoints. Access is granted only by the non-guessable token.
 * No account details or email addresses are returned.
 */
@RestController
@RequestMapping("/api/notifications/unsubscribe")
@RequiredArgsConstructor
public class UnsubscribeController {

    private final InstitutionFollowService followService;

    @GetMapping
    public ResponseEntity<Map<String, String>> preview(@RequestParam String token) {
        InstitutionFollowDTO result = followService.previewUnsubscribe(token);
        return ResponseEntity.ok(Map.of(
                "institutionName", result.getInstitutionName(),
                "status", result.getUnsubscribedAt() != null ? "unsubscribed" : "active"));
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> unsubscribe(@RequestBody Map<String, String> body) {
        InstitutionFollowDTO result = followService.unsubscribe(body == null ? null : body.get("token"));
        return ResponseEntity.ok(Map.of(
                "institutionName", result.getInstitutionName(),
                "status", "unsubscribed"));
    }
}
