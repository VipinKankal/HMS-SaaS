package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.dto.response.DoctorAdviceResponse;
import com.hms.modules.receptionist.service.DoctorAdviceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/doctor-advice")
public class DoctorAdviceController {

    private final DoctorAdviceService service;

    public DoctorAdviceController(DoctorAdviceService service) {
        this.service = service;
    }
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<ApiResponse<List<DoctorAdviceResponse>>> listForPatient(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listActiveAdviceForPatient(patientId), "Advice retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorAdviceResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Advice retrieved", requestId));
    }
}
