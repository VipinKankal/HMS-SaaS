package com.hms.modules.invitation.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.dto.request.InvitationAcceptRequest;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.modules.invitation.dto.response.InvitationAcceptResponse;
import com.hms.modules.invitation.dto.response.InvitationValidateResponse;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "invitation")
@RestController
@RequestMapping("/api/v1/invitations")
public class HospitalOwnerInvitationController {

    private final HospitalOwnerInvitationService service;

    public HospitalOwnerInvitationController(HospitalOwnerInvitationService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Hospital Owner Invitation", description = "list Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<HospitalOwnerInvitationResponse>>> list(
            @RequestParam UUID organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(organizationId, status, page, size), "Invitations retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Hospital Owner Invitation", description = "create Hospital Owner Invitation. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<HospitalOwnerInvitationResponse>> create(
            @Valid @RequestBody HospitalOwnerInvitationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Invitation sent", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "validate Hospital Owner Invitation", description = "validate Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<InvitationValidateResponse>> validate(
            @RequestParam String token,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.validate(token, httpRequest.getServerName()), "Invitation validated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "accept Hospital Owner Invitation", description = "accept Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/accept")
    public ResponseEntity<ApiResponse<InvitationAcceptResponse>> accept(
            @Valid @RequestBody InvitationAcceptRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.accept(request, httpRequest.getServerName()), "Invitation accepted", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Hospital Owner Invitation", description = "revoke Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<HospitalOwnerInvitationResponse>> revoke(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.revoke(id), "Invitation revoked", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "resend Hospital Owner Invitation", description = "resend Hospital Owner Invitation. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/resend")
    public ResponseEntity<ApiResponse<HospitalOwnerInvitationResponse>> resend(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.resend(id), "Invitation reissued", requestId));
    }
}
