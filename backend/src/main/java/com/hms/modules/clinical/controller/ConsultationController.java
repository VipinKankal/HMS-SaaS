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

import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.service.ConsultationService;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1")
public class ConsultationController {

    private final ConsultationService service;

    public ConsultationController(ConsultationService service) {
        this.service = service;
    }
    @GetMapping({"/opd-visits/{visitId}/consultations", "/opd/visits/{visitId}/consultation"})
    public ResponseEntity<ApiResponse<List<ConsultationResponse>>> list(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<ConsultationResponse> list = service.listByVisit(visitId);
        return ResponseEntity.ok(ApiResponse.success(list, "Consultations retrieved", requestId));
    }
    @PostMapping({"/opd-visits/{visitId}/consultations", "/opd/visits/{visitId}/consultation"})
    public ResponseEntity<ApiResponse<ConsultationResponse>> create(
            @PathVariable UUID visitId,
            @Valid @RequestBody ConsultationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(visitId, request), "Consultation created", requestId));
    }
    @GetMapping("/consultations/{consultationId}")
    public ResponseEntity<ApiResponse<ConsultationResponse>> get(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(consultationId), "Consultation retrieved", requestId));
    }
    @PutMapping("/consultations/{consultationId}")
    public ResponseEntity<ApiResponse<ConsultationResponse>> update(
            @PathVariable UUID consultationId,
            @Valid @RequestBody ConsultationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(consultationId, request), "Consultation updated", requestId));
    }
    @PostMapping("/consultations/{consultationId}/complete")
    public ResponseEntity<ApiResponse<ConsultationResponse>> complete(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(consultationId), "Consultation completed", requestId));
    }
    @PostMapping("/consultations/{consultationId}/amend")
    public ResponseEntity<ApiResponse<ConsultationResponse>> amend(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(consultationId), "Consultation amended", requestId));
    }
}
