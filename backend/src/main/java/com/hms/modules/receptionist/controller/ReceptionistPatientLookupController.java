package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.receptionist.service.ReceptionistPatientLookupService;
import com.hms.modules.receptionist.dto.request.AadhaarLookupRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/receptionist/patient-lookup")
public class ReceptionistPatientLookupController {
    private final ReceptionistPatientLookupService service;
    public ReceptionistPatientLookupController(ReceptionistPatientLookupService service) { this.service = service; }

    @io.swagger.v3.oas.annotations.Operation(summary = "by Hospital Patient Id Receptionist Patient Lookup", description = "by Hospital Patient Id Receptionist Patient Lookup. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping(params = "hospitalPatientId")
    public ResponseEntity<ApiResponse<PatientResponse>> byHospitalPatientId(
            @RequestParam String hospitalPatientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.byHospitalPatientId(hospitalPatientId), "Patient record found", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "by Aadhaar Number Receptionist Patient Lookup", description = "by Aadhaar Number Receptionist Patient Lookup. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/aadhaar")
    public ResponseEntity<ApiResponse<PatientResponse>> byAadhaarNumber(
            @jakarta.validation.Valid @RequestBody AadhaarLookupRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.byAadhaarNumber(request.aadhaarNumber()), "Patient record found", requestId));
    }
}
