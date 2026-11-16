package com.hms.modules.breakglass.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.modules.breakglass.dto.request.BreakGlassRequest;
import com.hms.modules.breakglass.dto.response.BreakGlassGrantResponse;
import com.hms.modules.breakglass.service.BreakGlassService;
import com.hms.common.response.ApiResponse;
import com.hms.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1/security/break-glass")
public class BreakGlassController {

    private final BreakGlassService service;
    private final AuthorizationService authorization;

    public BreakGlassController(BreakGlassService service, AuthorizationService authorization) {
        this.service = service;
        this.authorization = authorization;
    }
    @PostMapping
    public ApiResponse<BreakGlassGrantResponse> grant(
            @Valid @RequestBody BreakGlassRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.grant(authorization.currentUserId(), request),
                "Break-glass access granted", requestId);
    }
    @GetMapping("/active")
    public ApiResponse<List<BreakGlassGrantResponse>> active(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.activeGrants(authorization.currentUserId()),
                "Active break-glass grants", requestId);
    }
    @DeleteMapping("/{id}")
    public ApiResponse<Void> revoke(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.revoke(authorization.currentUserId(), id);
        return ApiResponse.success(null, "Break-glass grant revoked", requestId);
    }
}
