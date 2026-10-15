package com.hms.clinical.controller;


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

import com.hms.clinical.dto.request.ConsultationRequest;
import com.hms.clinical.dto.response.ConsultationResponse;
import com.hms.clinical.service.ConsultationService;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
@io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
@RestController
@RequestMapping("/api/v1")
public class ConsultationController {

    private final ConsultationService service;

    public ConsultationController(ConsultationService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Consultation", description = "list Consultation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @GetMapping({"/opd-visits/{visitId}/consultations", "/opd/visits/{visitId}/consultation"})
    public ResponseEntity<ApiResponse<List<ConsultationResponse>>> list(
            @PathVariable UUID visitId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<ConsultationResponse> list = service.listByVisit(visitId);
        return ResponseEntity.ok(ApiResponse.success(list, "Consultations retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Consultation", description = "create Consultation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @PostMapping({"/opd-visits/{visitId}/consultations", "/opd/visits/{visitId}/consultation"})
    public ResponseEntity<ApiResponse<ConsultationResponse>> create(
            @PathVariable UUID visitId,
            @Valid @RequestBody ConsultationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(visitId, request), "Consultation created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Consultation", description = "get Consultation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @GetMapping("/consultations/{consultationId}")
    public ResponseEntity<ApiResponse<ConsultationResponse>> get(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(consultationId), "Consultation retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Consultation", description = "update Consultation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @PutMapping("/consultations/{consultationId}")
    public ResponseEntity<ApiResponse<ConsultationResponse>> update(
            @PathVariable UUID consultationId,
            @Valid @RequestBody ConsultationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(consultationId, request), "Consultation updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "complete Consultation", description = "complete Consultation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @PostMapping("/consultations/{consultationId}/complete")
    public ResponseEntity<ApiResponse<ConsultationResponse>> complete(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(consultationId), "Consultation completed", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "amend Consultation", description = "amend Consultation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @io.swagger.v3.oas.annotations.tags.Tag(name = "06 Doctor - Consultation")
    @PostMapping("/consultations/{consultationId}/amend")
    public ResponseEntity<ApiResponse<ConsultationResponse>> amend(
            @PathVariable UUID consultationId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.amend(consultationId), "Consultation amended", requestId));
    }
}