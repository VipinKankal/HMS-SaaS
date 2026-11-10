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
@RestController
@RequestMapping("/api/v1/invitations")
public class HospitalOwnerInvitationController {

    private final HospitalOwnerInvitationService service;

    public HospitalOwnerInvitationController(HospitalOwnerInvitationService service) {
        this.service = service;
    }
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
    @PostMapping
    public ResponseEntity<ApiResponse<HospitalOwnerInvitationResponse>> create(
            @Valid @RequestBody HospitalOwnerInvitationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Invitation sent", requestId));
    }
    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<InvitationValidateResponse>> validate(
            @RequestParam String token,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.validate(token, httpRequest.getServerName()), "Invitation validated", requestId));
    }
    @PostMapping("/accept")
    public ResponseEntity<ApiResponse<InvitationAcceptResponse>> accept(
            @Valid @RequestBody InvitationAcceptRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.accept(request, httpRequest.getServerName()), "Invitation accepted", requestId));
    }
    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<HospitalOwnerInvitationResponse>> revoke(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.revoke(id), "Invitation revoked", requestId));
    }
    @PostMapping("/{id}/resend")
    public ResponseEntity<ApiResponse<HospitalOwnerInvitationResponse>> resend(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.resend(id), "Invitation reissued", requestId));
    }
}
