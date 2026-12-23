package com.hms.modules.auth.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.auth.dto.request.EmailChangeInitiationRequest;
import com.hms.modules.auth.dto.request.EmailChangeVerificationRequest;
import com.hms.modules.auth.dto.response.EmailChangeInitiationResponse;
import com.hms.modules.auth.dto.response.EmailChangeVerificationResponse;
import com.hms.modules.auth.service.EmailChangeService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/email-change")
public class EmailChangeController {
    private final EmailChangeService emailChanges;
    private final AuthorizationService authorization;

    public EmailChangeController(EmailChangeService emailChanges, AuthorizationService authorization) {
        this.emailChanges = emailChanges;
        this.authorization = authorization;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmailChangeInitiationResponse>> request(
            @Valid @RequestBody EmailChangeInitiationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        AuthenticatedUser user = authorization.currentUser();
        return ResponseEntity.accepted().body(ApiResponse.success(
                emailChanges.requestForSelf(user.userId(), user.organization().orElse(null),
                        user.branch().orElse(null), request.newEmail()),
                "Email verification sent to the requested address", requestId));
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<EmailChangeVerificationResponse>> verify(
            @Valid @RequestBody EmailChangeVerificationRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                emailChanges.verify(request.token(), httpRequest.getServerName()),
                "Email address verified", requestId));
    }
}
