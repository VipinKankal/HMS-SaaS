package com.hms.roles.superadmin.hospitals;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/super-admin/branch-registrations")
public class BranchRegistrationController {
    private final BranchRegistrationService service;
    public BranchRegistrationController(BranchRegistrationService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ApiResponse<BranchRegistrationResponse>> register(
            @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody BranchRegistrationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.register(key, request), "Branches registered", requestId));
    }
}
