package com.hms.modules.adminsetup.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.adminsetup.dto.AdminSetupPasswordRequest;
import com.hms.modules.adminsetup.dto.AdminSetupPasswordResponse;
import com.hms.modules.adminsetup.service.AdminInvitationSetupService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/admin")
public class AdminSetupController {

    private final AdminInvitationSetupService service;

    public AdminSetupController(AdminInvitationSetupService service) {
        this.service = service;
    }

    /**
     * @deprecated Use {@code POST /api/v1/invitations/accept}.
     */
    @Deprecated(since = "1.0", forRemoval = true)
    @PostMapping("/setup-password")
    public ResponseEntity<ApiResponse<AdminSetupPasswordResponse>> setupPassword(
            @Valid @RequestBody AdminSetupPasswordRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        var user = service.setupPassword(request.token(), request.email(), request.password(),
                request.firstName(), request.lastName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(new AdminSetupPasswordResponse(user.getId(),
                        user.getOrganizationId(), null, user.getEmail(), user.getStatus()),
                        "Admin password setup completed", requestId));
    }
}
