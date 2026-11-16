package com.hms.modules.owneraccount.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.owneraccount.dto.OwnerSetupPasswordRequest;
import com.hms.modules.owneraccount.dto.OwnerSetupPasswordResponse;
import com.hms.modules.owneraccount.service.OwnerAccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/owner")
public class OwnerAccountController {

    private final OwnerAccountService service;

    public OwnerAccountController(OwnerAccountService service) {
        this.service = service;
    }

    @PostMapping("/setup-password")
    public ResponseEntity<ApiResponse<OwnerSetupPasswordResponse>> setupPassword(
            @Valid @RequestBody OwnerSetupPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var user = service.setupPassword(request.token(), request.email(), request.password(),
                request.firstName(), request.lastName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(new OwnerSetupPasswordResponse(user.getId(),
                        user.getOrganizationId(), user.getEmail(), user.getStatus()),
                        "Owner password setup completed", requestId));
    }
}
