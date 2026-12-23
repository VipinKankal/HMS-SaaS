package com.hms.modules.staff.controller;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.dto.response.AuditLogResponse;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.staff.dto.request.StaffAccountStatusRequest;
import com.hms.modules.staff.dto.request.StaffChecklistUpdateRequest;
import com.hms.modules.staff.dto.request.StaffDocumentVerifyRequest;
import com.hms.modules.staff.dto.request.StaffDocumentUploadRequest;
import com.hms.modules.staff.dto.request.StaffInvitationAcceptRequest;
import com.hms.modules.staff.dto.request.StaffOnboardRequest;
import com.hms.modules.staff.dto.request.StaffProfileUpdateRequest;
import com.hms.modules.staff.dto.request.StaffRemovalRequest;
import com.hms.modules.staff.dto.request.StaffRoleChangeRequest;
import com.hms.modules.staff.dto.request.StaffShiftAssignRequest;
import com.hms.modules.staff.dto.request.StaffShiftUpdateRequest;
import com.hms.modules.staff.dto.request.ShiftDefinitionRequest;
import com.hms.modules.staff.dto.response.ShiftDefinitionResponse;
import com.hms.modules.staff.dto.response.StaffAccountAccessResponse;
import com.hms.modules.staff.dto.response.StaffChecklistResponse;
import com.hms.modules.staff.dto.response.StaffDocumentResponse;
import com.hms.modules.staff.dto.response.StaffInvitationAcceptResponse;
import com.hms.modules.staff.dto.response.StaffInvitationResponse;
import com.hms.modules.staff.dto.response.StaffInvitationValidateResponse;
import com.hms.modules.staff.dto.response.StaffOnboardResponse;
import com.hms.modules.staff.dto.response.StaffProfileResponse;
import com.hms.modules.staff.dto.response.StaffRoleOption;
import com.hms.modules.staff.dto.response.StaffShiftResponse;
import com.hms.modules.staff.dto.response.StaffSummaryResponse;
import com.hms.modules.staff.dto.response.StaffWeekScheduleResponse;
import com.hms.modules.staff.service.StaffAccessService;
import com.hms.modules.staff.service.StaffAuditHistoryService;
import com.hms.modules.staff.service.StaffChecklistService;
import com.hms.modules.staff.service.StaffDirectoryService;
import com.hms.modules.staff.service.StaffDocumentService;
import com.hms.modules.staff.service.StaffInvitationService;
import com.hms.modules.staff.service.StaffOnboardingService;
import com.hms.modules.staff.service.StaffRoleChangeService;
import com.hms.modules.staff.service.StaffRemovalService;
import com.hms.modules.staff.service.StaffScopeService;
import com.hms.modules.staff.service.StaffShiftService;
@RestController
@RequestMapping("/api/v1/staff")
public class StaffController {

    private final StaffOnboardingService onboardingService;
    private final StaffInvitationService invitationService;
    private final StaffDirectoryService directoryService;
    private final StaffAccessService accessService;
    private final StaffRoleChangeService roleChangeService;
    private final StaffShiftService shiftService;
    private final StaffChecklistService checklistService;
    private final StaffDocumentService documentService;
    private final StaffAuditHistoryService auditHistoryService;
    private final StaffScopeService scope;
    private final StaffRemovalService removalService;

    public StaffController(StaffOnboardingService onboardingService,
                           StaffInvitationService invitationService,
                           StaffDirectoryService directoryService,
                           StaffAccessService accessService,
                           StaffRoleChangeService roleChangeService,
                           StaffShiftService shiftService,
                           StaffChecklistService checklistService,
                           StaffDocumentService documentService,
                           StaffAuditHistoryService auditHistoryService,
                           StaffScopeService scope,
                           StaffRemovalService removalService) {
        this.onboardingService = onboardingService;
        this.invitationService = invitationService;
        this.directoryService = directoryService;
        this.accessService = accessService;
        this.roleChangeService = roleChangeService;
        this.shiftService = shiftService;
        this.checklistService = checklistService;
        this.documentService = documentService;
        this.auditHistoryService = auditHistoryService;
        this.scope = scope;
        this.removalService = removalService;
    }

    // ------------------------------------------------------------------ onboarding ----
    @PostMapping("/onboarding")
    public ResponseEntity<ApiResponse<StaffOnboardResponse>> onboard(
            @Valid @RequestBody StaffOnboardRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                onboardingService.onboard(request), "Staff onboarding initiated", requestId));
    }

    // --------------------------------------------------------------- invitations ----
    @GetMapping("/invitations")
    public ResponseEntity<ApiResponse<PageResponse<StaffInvitationResponse>>> listInvitations(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.list(branchId, status, page, size), "Staff invitations retrieved", requestId));
    }
    @GetMapping("/invitations/validate")
    public ResponseEntity<ApiResponse<StaffInvitationValidateResponse>> validateInvitation(
            @RequestParam String token,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.validate(token, httpRequest.getServerName()), "Invitation validated", requestId));
    }
    @PostMapping("/invitations/accept")
    public ResponseEntity<ApiResponse<StaffInvitationAcceptResponse>> acceptInvitation(
            @Valid @RequestBody StaffInvitationAcceptRequest request,
            HttpServletRequest httpRequest,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.accept(request, httpRequest.getServerName()), "Invitation accepted", requestId));
    }
    @GetMapping("/invitations/{id}")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> getInvitation(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.get(id), "Staff invitation retrieved", requestId));
    }
    @PostMapping("/invitations/{id}/resend")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> resendInvitation(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.resend(id), "Invitation resent", requestId));
    }
    @PostMapping("/invitations/{id}/revoke")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> revokeInvitation(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.revoke(id), "Invitation revoked", requestId));
    }

    // ----------------------------------------------------------------- directory ----
    @GetMapping("/directory")
    public ResponseEntity<ApiResponse<PageResponse<StaffSummaryResponse>>> listDirectory(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String accountStatus,
            @RequestParam(required = false) String roleCode,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                directoryService.list(branchId, status, accountStatus, roleCode, departmentId, query, page, size),
                "Staff directory retrieved", requestId));
    }
    @GetMapping("/{staffId}/profile")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> getProfile(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                directoryService.getProfile(staffId), "Staff profile retrieved", requestId));
    }
    @PatchMapping("/{staffId}/profile")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> updateProfile(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffProfileUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                directoryService.updateProfile(staffId, request), "Staff profile updated", requestId));
    }

    @PostMapping("/{staffId}/remove")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> removeStaff(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffRemovalRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                removalService.remove(staffId, request), "Staff access revoked and record retained", requestId));
    }

    // ------------------------------------------------------------ account access ----
    @GetMapping("/{staffId}/access")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> getAccess(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.getAccess(staffId), "Staff account access retrieved", requestId));
    }
    @PatchMapping("/{staffId}/access/status")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> updateAccountStatus(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffAccountStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.updateAccountStatus(staffId, request), "Staff account status updated", requestId));
    }
    @PostMapping("/{staffId}/access/unlock")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> unlock(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.unlock(staffId), "Staff account unlocked", requestId));
    }
    @PostMapping("/{staffId}/access/resend-invitation")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> resendActivationInvitation(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.resendActivationInvitation(staffId),
                "Staff activation invitation sent", requestId));
    }
    @PostMapping("/{staffId}/access/password-reset")
    public ResponseEntity<ApiResponse<Void>> sendPasswordReset(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        accessService.sendPasswordReset(staffId);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset email sent", requestId));
    }
    @PostMapping("/{staffId}/access/revoke-sessions")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> revokeSessions(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.revokeSessions(staffId), "Staff sessions revoked", requestId));
    }

    // --------------------------------------------------------------------- roles ----
    @GetMapping("/roles/options")
    public ResponseEntity<ApiResponse<List<StaffRoleOption>>> listRoleOptions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleChangeService.listRoleOptions(), "Staff role options retrieved", requestId));
    }
    @PatchMapping("/{staffId}/role")
    public ResponseEntity<ApiResponse<List<StaffRoleOption>>> changeRole(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffRoleChangeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleChangeService.changeRole(staffId, request), "Staff role changed", requestId));
    }

    // -------------------------------------------------------------------- shifts ----
    @GetMapping("/shifts/definitions")
    public ResponseEntity<ApiResponse<List<ShiftDefinitionResponse>>> listDefinitions(
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.listDefinitions(branchId), "Shift definitions retrieved", requestId));
    }
    @PostMapping("/shifts/definitions")
    public ResponseEntity<ApiResponse<ShiftDefinitionResponse>> createDefinition(
            @RequestParam UUID branchId,
            @Valid @RequestBody ShiftDefinitionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                shiftService.createDefinition(branchId, request), "Shift definition created", requestId));
    }
    @PatchMapping("/shifts/definitions/{definitionId}")
    public ResponseEntity<ApiResponse<ShiftDefinitionResponse>> updateDefinition(
            @PathVariable UUID definitionId,
            @Valid @RequestBody ShiftDefinitionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.updateDefinition(definitionId, request), "Shift definition updated", requestId));
    }
    @PostMapping("/shifts/definitions/{definitionId}/deactivate")
    public ResponseEntity<ApiResponse<ShiftDefinitionResponse>> deactivateDefinition(
            @PathVariable UUID definitionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.deactivateDefinition(definitionId), "Shift definition deactivated", requestId));
    }
    @PostMapping("/shifts/assignments")
    public ResponseEntity<ApiResponse<StaffShiftResponse>> assignShift(
            @RequestParam UUID branchId,
            @Valid @RequestBody StaffShiftAssignRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                shiftService.assign(branchId, request), "Staff shift assigned", requestId));
    }
    @PatchMapping("/shifts/assignments/{shiftId}")
    public ResponseEntity<ApiResponse<StaffShiftResponse>> updateShift(
            @PathVariable UUID shiftId,
            @Valid @RequestBody StaffShiftUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.update(shiftId, request), "Staff shift updated", requestId));
    }
    @PostMapping("/shifts/assignments/{shiftId}/cancel")
    public ResponseEntity<ApiResponse<StaffShiftResponse>> cancelShift(
            @PathVariable UUID shiftId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.cancel(shiftId), "Staff shift cancelled", requestId));
    }
    @GetMapping("/shifts/week-schedule")
    public ResponseEntity<ApiResponse<StaffWeekScheduleResponse>> weekSchedule(
            @RequestParam(required = false) UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.weekSchedule(branchId, weekStart), "Staff week schedule retrieved", requestId));
    }

    // ----------------------------------------------------------------- checklist ----
    @GetMapping("/{staffId}/checklist")
    public ResponseEntity<ApiResponse<StaffChecklistResponse>> getChecklist(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                checklistService.get(staffId), "Staff checklist retrieved", requestId));
    }
    @PatchMapping("/{staffId}/checklist")
    public ResponseEntity<ApiResponse<StaffChecklistResponse>> updateChecklist(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffChecklistUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                checklistService.update(staffId, request), "Staff checklist updated", requestId));
    }
    @GetMapping("/{staffId}/onboarding-summary")
    public ResponseEntity<ApiResponse<StaffProfileResponse.OnboardingSummary>> onboardingSummary(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                checklistService.summary(scope.requireStaff(staffId)), "Onboarding summary retrieved", requestId));
    }

    // ----------------------------------------------------------------- documents ----
    @PostMapping("/documents")
    public ResponseEntity<ApiResponse<StaffDocumentResponse>> uploadDocument(
            @Valid @RequestBody StaffDocumentUploadRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                documentService.upload(request), "Staff document registered", requestId));
    }
    @GetMapping("/documents")
    public ResponseEntity<ApiResponse<List<StaffDocumentResponse>>> listDocuments(
            @RequestParam UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                documentService.list(staffId), "Staff documents retrieved", requestId));
    }
    @PatchMapping("/documents/{metadataId}/verify")
    public ResponseEntity<ApiResponse<StaffDocumentResponse>> verifyDocument(
            @PathVariable UUID metadataId,
            @Valid @RequestBody StaffDocumentVerifyRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                documentService.verify(metadataId, request), "Staff document verified", requestId));
    }
    @DeleteMapping("/documents/{metadataId}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable UUID metadataId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        documentService.delete(metadataId);
        return ResponseEntity.ok(ApiResponse.success(null, "Staff document removed", requestId));
    }

    // --------------------------------------------------------------------- audit ----
    @GetMapping("/audit")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> auditHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                auditHistoryService.history(page, size, branchId, from, to, module, action),
                "Staff audit history retrieved", requestId));
    }
    @GetMapping("/audit/recent")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> recentAudit(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                auditHistoryService.recent(limit, branchId), "Recent staff activity retrieved", requestId));
    }
}
