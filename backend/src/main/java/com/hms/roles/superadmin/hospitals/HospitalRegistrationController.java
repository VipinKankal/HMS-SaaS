package com.hms.roles.superadmin.hospitals;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/super-admin/hospital-registrations")
public class HospitalRegistrationController {
    private final HospitalRegistrationService service;
    public HospitalRegistrationController(HospitalRegistrationService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ApiResponse<HospitalRegistrationResponse>> register(
            @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody HospitalRegistrationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.register(key, request), "Hospital registered", requestId));
    }
}
