package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.response.DoctorAdviceResponse;
import com.hms.receptionist.service.DoctorAdviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "07 Receptionist - Doctor Advice")
@RestController
@RequestMapping("/api/v1/doctor-advice")
public class DoctorAdviceController {

    private final DoctorAdviceService service;

    public DoctorAdviceController(DoctorAdviceService service) {
        this.service = service;
    }

    @Operation(summary = "List active admission advice for patient")
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<ApiResponse<List<DoctorAdviceResponse>>> listForPatient(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listActiveAdviceForPatient(patientId), "Advice retrieved", requestId));
    }

    @Operation(summary = "Get doctor advice")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorAdviceResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Advice retrieved", requestId));
    }
}
