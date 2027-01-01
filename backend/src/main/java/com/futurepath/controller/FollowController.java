package com.futurepath.controller;

import com.futurepath.dto.ApplicationNotificationDTO;
import com.futurepath.dto.FollowRequestDTO;
import com.futurepath.dto.InstitutionFollowDTO;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.ApplicationNotificationService;
import com.futurepath.service.InstitutionFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Student follow controls and own notification history. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class FollowController {

    private final InstitutionFollowService followService;
    private final ApplicationNotificationService notificationService;

    @GetMapping("/follows")
    public ResponseEntity<List<InstitutionFollowDTO>> getFollows(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(followService.listForUser(requireUser(actor)));
    }

    @PostMapping("/follows")
    public ResponseEntity<InstitutionFollowDTO> follow(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestBody FollowRequestDTO request) {
        return ResponseEntity.ok(followService.follow(requireUser(actor), request));
    }

    @PutMapping("/follows/{institutionId}")
    public ResponseEntity<InstitutionFollowDTO> updatePreferences(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long institutionId,
            @RequestBody FollowRequestDTO request) {
        return ResponseEntity.ok(followService.updatePreferences(requireUser(actor), institutionId, request));
    }

    @DeleteMapping("/follows/{institutionId}")
    public ResponseEntity<Void> unfollow(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long institutionId) {
        followService.unfollow(requireUser(actor), institutionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<ApplicationNotificationDTO>> notifications(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(notificationService.historyForUser(requireUser(actor)));
    }

    private Long requireUser(AuthenticatedUser actor) {
        if (actor == null || actor.userId() == null) {
            throw new IllegalArgumentException("You must be signed in");
        }
        return actor.userId();
    }
}
