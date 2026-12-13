package com.hms.modules.patientbilling.controller;


import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.request.DirectPatientRefundRequest;
import com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundReceiptResponse;
import com.hms.modules.patientbilling.dto.response.ConsultationRefundReportResponse;
import com.hms.modules.patientbilling.service.PatientRefundService;
import com.hms.modules.patientbilling.service.PatientReceiptPdfService;
@RestController
@RequestMapping("/api/v1/patient-refunds")
public class PatientRefundController {

    private final PatientRefundService service;
    private final com.hms.common.idempotency.IdempotencyService idempotency;
    private final PatientReceiptPdfService pdfService;

    public PatientRefundController(
            PatientRefundService service,
            com.hms.common.idempotency.IdempotencyService idempotency,
            PatientReceiptPdfService pdfService) {
        this.service = service;
        this.idempotency = idempotency;
        this.pdfService = pdfService;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientRefundResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, status, page, size), "Patient refunds retrieved", requestId));
    }
    @GetMapping("/consultation-report")
    public ResponseEntity<ApiResponse<PageResponse<ConsultationRefundReportResponse>>> consultationReport(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.consultationReport(page, size), "Consultation refund report retrieved", requestId));
    }
    @GetMapping("/{refundId}")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> get(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(refundId), "Patient refund retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<PatientRefundResponse>> request(
            @Valid @RequestBody PatientRefundRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientRefundResponse response = key == null ? service.request(request)
                : idempotency.executeWithAuthorization(key, "REFUND", request,
                    PatientRefundResponse.class, () -> service.authorizeRequest(request),
                    () -> service.request(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "Patient refund requested", requestId));
    }

    @PostMapping("/direct")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> executeDirect(
            @Valid @RequestBody DirectPatientRefundRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientRefundResponse response = key == null
                ? service.executeDirect(request)
                : idempotency.executeWithAuthorization(
                        key, "DIRECT_REFUND", request, PatientRefundResponse.class,
                        () -> { }, () -> service.executeDirect(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                response, "Patient refund executed", requestId));
    }
    @PostMapping("/{refundId}/approve")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> approve(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.approve(refundId), "Patient refund approved", requestId));
    }
    @PostMapping("/{refundId}/process")
    public ResponseEntity<ApiResponse<PatientRefundResponse>> process(
            @PathVariable UUID refundId,
            @Valid @RequestBody(required = false) PatientRefundExecutionRequest execution,
            @org.springframework.web.bind.annotation.RequestHeader(name = "Idempotency-Key", required = false) String key,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientRefundResponse response;
        if (execution == null) {
            response = service.process(refundId);
        } else if (key == null) {
            response = service.process(refundId, execution);
        } else {
            response = idempotency.executeWithAuthorization(
                    key, "REFUND_PROCESS:" + refundId, execution, PatientRefundResponse.class,
                    () -> service.authorizeProcessing(refundId),
                    () -> service.process(refundId, execution));
        }
        return ResponseEntity.ok(ApiResponse.success(
                response, "Patient refund processed", requestId));
    }

    @GetMapping("/{refundId}/receipt")
    public ResponseEntity<ApiResponse<PatientRefundReceiptResponse>> receipt(
            @PathVariable UUID refundId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.receipt(refundId), "Patient refund receipt retrieved", requestId));
    }

    @GetMapping("/{refundId}/receipt/pdf")
    public ResponseEntity<byte[]> receiptPdf(
            @PathVariable UUID refundId,
            @RequestParam(defaultValue = "true") boolean download) {
        PatientRefundReceiptResponse receipt = service.receipt(refundId);
        String base = receipt.refundReceiptNumber() == null
                ? "refund-receipt"
                : receipt.refundReceiptNumber().replaceAll("[^A-Za-z0-9._-]", "-");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setCacheControl("no-store");
        headers.setContentDisposition((download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(base + ".pdf").build());
        return new ResponseEntity<>(pdfService.refund(receipt), headers, HttpStatus.OK);
    }
}
