package com.hms.modules.dicom.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.dicom.service.PacsService;
import com.hms.modules.patientbilling.security.PaymentWebhookSignatureVerifier;
@io.swagger.v3.oas.annotations.tags.Tag(name = "DICOM & PACS")
@RestController
@RequestMapping("/api/v1/webhooks/pacs")
public class PacsWebhookController {

    /** Documentation projection; runtime map parsing remains unchanged. */
    public record PacsCallback(
            @io.swagger.v3.oas.annotations.media.Schema(requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, allowableValues = {"STUDY_CREATED", "STUDY_UPDATED", "SERIES_CREATED", "SERIES_UPDATED"}) String eventType,
            @io.swagger.v3.oas.annotations.media.Schema(requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, example = "2.25.123456789") String studyInstanceUid,
            @io.swagger.v3.oas.annotations.media.Schema(description = "Required for series events", example = "2.25.987654321") String seriesInstanceUid) { }

    private final PacsService service;
    private final PaymentWebhookSignatureVerifier signatures;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;

    public PacsWebhookController(PacsService service,
                                 PaymentWebhookSignatureVerifier signatures,
                                 com.fasterxml.jackson.databind.ObjectMapper mapper) {
        this.service = service;
        this.signatures = signatures;
        this.mapper = mapper;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "process Notification Pacs Webhook", description = "process Notification Pacs Webhook. Service authorization checks include PACS_STUDY_SYNC. Checks may depend on request data and tenant scope. Signed callback: HMAC-SHA256 over timestamp + dot + exact JSON bytes; timestamp must be within 300 seconds.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, String>>> processNotification(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @io.swagger.v3.oas.annotations.media.Content(mediaType = "application/json", schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = PacsCallback.class)))
            @RequestBody byte[] body,
            @org.springframework.web.bind.annotation.RequestHeader(name = "X-Webhook-Timestamp", required = false) String timestamp,
            @org.springframework.web.bind.annotation.RequestHeader(name = "X-Webhook-Signature", required = false) String signature,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        signatures.verify(body, timestamp, signature);
        Map<String, Object> payload;
        try { payload = mapper.readValue(body, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() { }); }
        catch (java.io.IOException exception) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "PACS webhook payload is malformed");
        }
        if (payload == null) throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "PACS webhook payload is required");

        String eventType = (String) payload.get("eventType");
        String studyInstanceUid = (String) payload.get("studyInstanceUid");
        String seriesInstanceUid = (String) payload.get("seriesInstanceUid");

        if (eventType == null || studyInstanceUid == null) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "eventType and studyInstanceUid are required");
        }

        String actionTaken;
        switch (eventType) {
            case "STUDY_CREATED", "STUDY_UPDATED" -> {
                service.syncStudyByStudyInstanceUid(studyInstanceUid);
                actionTaken = "synced_study";
            }
            case "SERIES_CREATED", "SERIES_UPDATED" -> {
                if (seriesInstanceUid == null) {
                    throw new com.hms.common.exception.BusinessValidationException("INVALID_REQUEST", "seriesInstanceUid required for series events");
                }
                service.syncSeriesByInstanceUid(seriesInstanceUid);
                actionTaken = "synced_series";
            }
            default -> throw new com.hms.common.exception.BusinessValidationException("UNSUPPORTED_EVENT", "Unknown PACS event type: " + eventType);
        }

        return ResponseEntity.ok(ApiResponse.success(
                Map.of("action", actionTaken), "PACS webhook processed", requestId));
    }
}
