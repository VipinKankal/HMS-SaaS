package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.response.PatientProfileResponse;
import com.hms.receptionist.service.PatientProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/receptionist/patient-profile")
public class PatientProfileController {

    private final PatientProfileService service;

    public PatientProfileController(PatientProfileService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Profile Patient Profile", description = "get Profile Patient Profile. Service authorization checks include RECEP_PATIENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{patientId}")
    public ResponseEntity<ApiResponse<PatientProfileResponse>> getProfile(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getProfile(patientId), "Patient profile retrieved", requestId));
    }
}
