package com.futurepath.service;

import com.futurepath.entity.ApplicationRequest;
import com.futurepath.repository.ApplicationRequestRepository;
import com.stripe.Stripe;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@Slf4j
public class PaymentService {

    private final ApplicationRequestRepository requestRepository;

    @Value("${stripe.secret-key:}")
    private String secretKey;

    @Value("${stripe.webhook-secret:}")
    private String webhookSecret;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public PaymentService(ApplicationRequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    public String createCheckoutSession(Long requestId) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("Stripe is not configured. Set STRIPE_SECRET_KEY.");
        }
        ApplicationRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Application request was not found"));

        Stripe.apiKey = secretKey;
        long amountInCents = request.getAssistanceFee().multiply(BigDecimal.valueOf(100)).longValue();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(frontendUrl + "/student?payment=success&request=" + requestId)
                .setCancelUrl(frontendUrl + "/student?payment=cancelled&request=" + requestId)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("zar")
                                .setUnitAmount(amountInCents)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("FuturePath assistance fee")
                                        .build())
                                .build())
                        .build())
                .putMetadata("requestId", String.valueOf(requestId))
                .build();

        try {
            Session session = Session.create(params);
            return session.getUrl();
        } catch (Exception exception) {
            log.error("Stripe checkout creation failed: {}", exception.getMessage());
            throw new IllegalStateException("Could not start payment. Please try again.");
        }
    }

    public void handleWebhook(String payload, String signatureHeader) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.warn("Stripe webhook secret is not configured. Ignoring webhook.");
            return;
        }
        try {
            com.stripe.model.Event event = com.stripe.net.Webhook.constructEvent(payload, signatureHeader, webhookSecret);
            if ("checkout.session.completed".equals(event.getType())) {
                com.stripe.model.checkout.Session session = (com.stripe.model.checkout.Session) event.getDataObjectDeserializer().getObject().orElse(null);
                if (session != null && session.getMetadata() != null) {
                    String requestIdValue = session.getMetadata().get("requestId");
                    if (requestIdValue != null) {
                        Long requestId = Long.valueOf(requestIdValue);
                        requestRepository.findById(requestId).ifPresent(request -> markPaid(request, session));
                    }
                }
            }
        } catch (Exception exception) {
            log.error("Stripe webhook handling failed: {}", exception.getMessage());
            throw new IllegalArgumentException("Invalid Stripe webhook");
        }
    }

    private void markPaid(ApplicationRequest request, Session session) {
        if (Boolean.TRUE.equals(request.getPaymentReceived())) {
            log.info("Ignoring duplicate payment event for request {}", request.getId());
            return;
        }
        long expectedAmount = request.getAssistanceFee().multiply(BigDecimal.valueOf(100)).longValue();
        Long paidAmount = session.getAmountTotal();
        String currency = session.getCurrency();
        if (paidAmount == null || paidAmount != expectedAmount || currency == null
                || !"zar".equalsIgnoreCase(currency)) {
            log.error("Payment amount mismatch for request {}: expected {} zar cents, got {} {}",
                    request.getId(), expectedAmount, paidAmount, currency);
            return;
        }
        request.setPaymentReceived(true);
        request.setStripeSessionId(session.getId());
        requestRepository.save(request);
        log.info("Payment recorded for request {} (session {})", request.getId(), session.getId());
    }
}
