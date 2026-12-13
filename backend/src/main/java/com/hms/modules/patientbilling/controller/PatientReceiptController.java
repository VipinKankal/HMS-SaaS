package com.hms.modules.patientbilling.controller;


import org.springframework.http.HttpStatus;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientbilling.dto.response.PatientPaymentCollectionReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.service.PatientReceiptPdfService;
import com.hms.modules.patientbilling.service.PatientReceiptService;
@RestController
@RequestMapping("/api/v1/patient-receipts")
public class PatientReceiptController {

    private final PatientReceiptService service;
    private final PatientReceiptPdfService pdfService;

    public PatientReceiptController(PatientReceiptService service, PatientReceiptPdfService pdfService) {
        this.service = service;
        this.pdfService = pdfService;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PatientReceiptResponse>>> list(
            @RequestParam(required = false) UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(patientId, page, size), "Patient receipts retrieved", requestId));
    }
    @GetMapping("/{receiptId}")
    public ResponseEntity<ApiResponse<PatientReceiptResponse>> get(
            @PathVariable UUID receiptId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(receiptId), "Patient receipt retrieved", requestId));
    }

    @GetMapping("/payment/{paymentId}")
    public ResponseEntity<ApiResponse<PatientReceiptResponse>> getByPayment(
            @PathVariable UUID paymentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getByPayment(paymentId), "Patient payment receipt retrieved", requestId));
    }

    @GetMapping("/collection/{collectionId}")
    public ResponseEntity<ApiResponse<PatientPaymentCollectionReceiptResponse>> getCollectionReceipt(
            @PathVariable UUID collectionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getCollectionReceipt(collectionId), "Mixed payment collection receipt retrieved", requestId));
    }

    @GetMapping("/{receiptId}/pdf")
    public ResponseEntity<byte[]> pdf(
            @PathVariable UUID receiptId,
            @RequestParam(defaultValue = "true") boolean download,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientReceiptResponse receipt = service.get(receiptId);
        HttpHeaders headers = pdfHeaders(download, safeFileName(receipt.receiptNumber(), "payment-receipt"));
        return new ResponseEntity<>(pdfService.payment(receipt), headers, HttpStatus.OK);
    }

    @GetMapping("/collection/{collectionId}/pdf")
    public ResponseEntity<byte[]> collectionPdf(
            @PathVariable UUID collectionId,
            @RequestParam(defaultValue = "true") boolean download,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        PatientPaymentCollectionReceiptResponse receipt = service.getCollectionReceipt(collectionId);
        HttpHeaders headers = pdfHeaders(download, "collection-" + collectionId + ".pdf");
        return new ResponseEntity<>(pdfService.paymentCollection(receipt), headers, HttpStatus.OK);
    }

    private static HttpHeaders pdfHeaders(boolean download, String fileName) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setCacheControl("no-store");
        headers.setContentDisposition((download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(fileName).build());
        return headers;
    }

    private static String safeFileName(String receiptNumber, String fallback) {
        String base = receiptNumber == null ? fallback : receiptNumber.replaceAll("[^A-Za-z0-9._-]", "-");
        if (base.isBlank()) {
            base = fallback;
        }
        return base + ".pdf";
    }
}
