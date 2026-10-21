package com.hms.modules.patientbilling.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientbilling.dto.request.PatientPaymentWebhookRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.security.PaymentWebhookSignatureVerifier;
import com.hms.modules.patientbilling.service.PatientPaymentService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patient Billing")
@RestController
@RequestMapping("/api/v1/webhooks/payments")
public class PatientPaymentWebhookController {

    private final PatientPaymentService service;
    private final PaymentWebhookSignatureVerifier signatures;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;
    private final jakarta.validation.Validator validator;

    public PatientPaymentWebhookController(PatientPaymentService service, PaymentWebhookSignatureVerifier signatures,
                                          com.fasterxml.jackson.databind.ObjectMapper mapper, jakarta.validation.Validator validator) {
        this.service = service;
        this.signatures = signatures;
        this.mapper = mapper;
        this.validator = validator;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "process Payment Patient Payment Webhook", description = "process Payment Patient Payment Webhook. Signed callback: HMAC-SHA256 over timestamp + dot + exact JSON bytes; timestamp must be within 300 seconds.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/patient")
    public ResponseEntity<ApiResponse<PatientPaymentResponse>> processPayment(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @io.swagger.v3.oas.annotations.media.Content(mediaType = "application/json", schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = PatientPaymentWebhookRequest.class)))
            @RequestBody byte[] body,
            @org.springframework.web.bind.annotation.RequestHeader(name = "X-Webhook-Timestamp", required = false) String timestamp,
            @org.springframework.web.bind.annotation.RequestHeader(name = "X-Webhook-Signature", required = false) String signature,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        signatures.verify(body, timestamp, signature);
        PatientPaymentWebhookRequest request;
        try { request = mapper.readValue(body, PatientPaymentWebhookRequest.class); }
        catch (java.io.IOException exception) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "Payment callback body is malformed");
        }
        if (request == null) throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "Payment callback body is required");
        var violations = validator.validate(request);
        if (!violations.isEmpty()) throw new jakarta.validation.ConstraintViolationException(violations);
        return ResponseEntity.ok(ApiResponse.success(
                service.completeFromGateway(request), "Payment webhook processed", requestId));
    }
}
