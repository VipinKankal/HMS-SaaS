package com.hms.modules.clinical.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.modules.clinical.dto.request.PrescriptionRequest;
import com.hms.modules.clinical.dto.response.PrescriptionResponse;
import com.hms.modules.clinical.service.PrescriptionService;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1")
public class PrescriptionController {

    private final PrescriptionService service;

    public PrescriptionController(PrescriptionService service) {
        this.service = service;
    }
    @GetMapping({"/opd-visits/{visitId}/prescriptions", "/opd/visits/{visitId}/prescriptions"})
    public ResponseEntity<ApiResponse<List<PrescriptionResponse>>> list(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByVisit(visitId), "Prescriptions retrieved", requestId));
    }
    @PostMapping({"/opd-visits/{visitId}/prescriptions", "/opd/visits/{visitId}/prescriptions"})
    public ResponseEntity<ApiResponse<PrescriptionResponse>> create(
            @PathVariable UUID visitId,
            @Valid @RequestBody PrescriptionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(visitId, request), "Prescription created", requestId));
    }
    @GetMapping("/prescriptions/{prescriptionId}")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> get(
            @PathVariable UUID prescriptionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(prescriptionId), "Prescription retrieved", requestId));
    }
    @PutMapping("/prescriptions/{prescriptionId}")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> update(
            @PathVariable UUID prescriptionId,
            @Valid @RequestBody PrescriptionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(prescriptionId, request), "Prescription updated", requestId));
    }
    @PostMapping("/prescriptions/{id}/activate")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> activate(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.activate(id), "Prescription activated", requestId));
    }
    @PostMapping("/prescriptions/{id}/complete")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> complete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(id), "Prescription completed", requestId));
    }
    @PostMapping("/prescriptions/{id}/cancel")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Prescription cancelled", requestId));
    }
}
