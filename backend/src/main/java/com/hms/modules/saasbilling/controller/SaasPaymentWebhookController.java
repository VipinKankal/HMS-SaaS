package com.hms.modules.saasbilling.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.saasbilling.dto.request.SaasPaymentWebhookRequest;
import com.hms.modules.saasbilling.dto.response.SaasPaymentResponse;
import com.hms.modules.saasbilling.service.SaasPaymentService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "SaaS Billing")
@RestController
@RequestMapping("/api/v1/webhooks/payments/saas")
public class SaasPaymentWebhookController {

    private final SaasPaymentService service;
    private final com.hms.modules.patientbilling.security.PaymentWebhookSignatureVerifier signatures;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;
    private final jakarta.validation.Validator validator;

    public SaasPaymentWebhookController(SaasPaymentService service,
                                        com.hms.modules.patientbilling.security.PaymentWebhookSignatureVerifier signatures,
                                        com.fasterxml.jackson.databind.ObjectMapper mapper,
                                        jakarta.validation.Validator validator) {
        this.service = service;
        this.signatures = signatures;
        this.mapper = mapper;
        this.validator = validator;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "process Payment Saas Payment Webhook", description = "process Payment Saas Payment Webhook. Signed callback: HMAC-SHA256 over timestamp + dot + exact JSON bytes; timestamp must be within 300 seconds.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping
    public ResponseEntity<ApiResponse<SaasPaymentResponse>> processPayment(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @io.swagger.v3.oas.annotations.media.Content(mediaType = "application/json", schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = SaasPaymentWebhookRequest.class)))
            @RequestBody byte[] body,
            @org.springframework.web.bind.annotation.RequestHeader(name = "X-Webhook-Timestamp", required = false) String timestamp,
            @org.springframework.web.bind.annotation.RequestHeader(name = "X-Webhook-Signature", required = false) String signature,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        signatures.verify(body, timestamp, signature);
        SaasPaymentWebhookRequest request;
        try { request = mapper.readValue(body, SaasPaymentWebhookRequest.class); }
        catch (java.io.IOException exception) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "Payment callback body is malformed");
        }
        if (request == null) throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "Payment callback body is required");
        var violations = validator.validate(request);
        if (!violations.isEmpty()) throw new jakarta.validation.ConstraintViolationException(violations);
        return ResponseEntity.ok(ApiResponse.success(
                service.completeFromGateway(request), "SaaS payment webhook processed", requestId));
    }
}
