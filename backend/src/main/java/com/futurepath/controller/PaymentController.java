package com.futurepath.controller;

import com.futurepath.dto.ApplicationRequestDTO;
import com.futurepath.entity.User;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.AccessControlService;
import com.futurepath.service.ApplicationRequestService;
import com.futurepath.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@CrossOrigin(origins = "${cors.allowed-origins}")
public class PaymentController {

    private final ApplicationRequestService requestService;
    private final PaymentService paymentService;
    private final AccessControlService accessControlService;

    @PostMapping("/checkout/{requestId}")
    public ResponseEntity<Map<String, String>> createCheckout(
            @PathVariable Long requestId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        ApplicationRequestDTO request = requestService.getRequestById(requestId);
        if (actor.role() == User.UserRole.STUDENT) {
            accessControlService.requireStudentOwner(request.getStudentId(), actor);
        } else {
            accessControlService.requireAdmin(actor);
        }
        String url = paymentService.createCheckoutSession(requestId);
        return ResponseEntity.ok(Map.of("checkoutUrl", url));
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        paymentService.handleWebhook(payload, signature);
        return ResponseEntity.ok().build();
    }
}