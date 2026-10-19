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
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/doctor-advice")
public class DoctorAdviceController {

    private final DoctorAdviceService service;

    public DoctorAdviceController(DoctorAdviceService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list For Patient Doctor Advice", description = "list For Patient Doctor Advice. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<ApiResponse<List<DoctorAdviceResponse>>> listForPatient(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listActiveAdviceForPatient(patientId), "Advice retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Doctor Advice", description = "get Doctor Advice. Service authorization checks include RECEP_ADMISSION_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorAdviceResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Advice retrieved", requestId));
    }
}
