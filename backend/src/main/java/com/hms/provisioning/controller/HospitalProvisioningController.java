package com.hms.provisioning.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.provisioning.dto.request.HospitalProvisioningRequest;
import com.hms.provisioning.dto.response.HospitalProvisioningResponse;
import com.hms.provisioning.service.HospitalProvisioningService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/super-admin/hospital-provisioning")
public class HospitalProvisioningController {
    private final HospitalProvisioningService service;
    public HospitalProvisioningController(HospitalProvisioningService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ApiResponse<HospitalProvisioningResponse>> provision(
            @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody HospitalProvisioningRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.provision(key, request), "Hospital provisioned", requestId));
    }
}
