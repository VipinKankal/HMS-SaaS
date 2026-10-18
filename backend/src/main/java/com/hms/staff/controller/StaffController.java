package com.hms.staff.controller;

import jakarta.validation.Valid;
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

import com.hms.audit.dto.response.AuditLogResponse;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.staff.dto.request.StaffAccountStatusRequest;
import com.hms.staff.dto.request.StaffChecklistUpdateRequest;
import com.hms.staff.dto.request.StaffDocumentVerifyRequest;
import com.hms.staff.dto.request.StaffDocumentUploadRequest;
import com.hms.staff.dto.request.StaffInvitationAcceptRequest;
import com.hms.staff.dto.request.StaffOnboardRequest;
import com.hms.staff.dto.request.StaffRoleChangeRequest;
import com.hms.staff.dto.request.StaffShiftAssignRequest;
import com.hms.staff.dto.request.StaffShiftUpdateRequest;
import com.hms.staff.dto.request.ShiftDefinitionRequest;
import com.hms.staff.dto.response.ShiftDefinitionResponse;
import com.hms.staff.dto.response.StaffAccountAccessResponse;
import com.hms.staff.dto.response.StaffChecklistResponse;
import com.hms.staff.dto.response.StaffDashboardResponse;
import com.hms.staff.dto.response.StaffDocumentResponse;
import com.hms.staff.dto.response.StaffInvitationAcceptResponse;
import com.hms.staff.dto.response.StaffInvitationResponse;
import com.hms.staff.dto.response.StaffInvitationValidateResponse;
import com.hms.staff.dto.response.StaffOnboardResponse;
import com.hms.staff.dto.response.StaffProfileResponse;
import com.hms.staff.dto.response.StaffRoleOption;
import com.hms.staff.dto.response.StaffShiftResponse;
import com.hms.staff.dto.response.StaffSummaryResponse;
import com.hms.staff.dto.response.StaffWeekScheduleResponse;
import com.hms.staff.service.StaffAccessService;
import com.hms.staff.service.StaffAuditHistoryService;
import com.hms.staff.service.StaffChecklistService;
import com.hms.staff.service.StaffDashboardService;
import com.hms.staff.service.StaffDirectoryService;
import com.hms.staff.service.StaffDocumentService;
import com.hms.staff.service.StaffInvitationService;
import com.hms.staff.service.StaffOnboardingService;
import com.hms.staff.service.StaffRoleChangeService;
import com.hms.staff.service.StaffScopeService;
import com.hms.staff.service.StaffShiftService;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Hospital Admin Staff")
@RestController
@RequestMapping("/api/v1/staff")
public class StaffController {

    private final StaffOnboardingService onboardingService;
    private final StaffInvitationService invitationService;
    private final StaffDashboardService dashboardService;
    private final StaffDirectoryService directoryService;
    private final StaffAccessService accessService;
    private final StaffRoleChangeService roleChangeService;
    private final StaffShiftService shiftService;
    private final StaffChecklistService checklistService;
    private final StaffDocumentService documentService;
    private final StaffAuditHistoryService auditHistoryService;
    private final StaffScopeService scope;

    public StaffController(StaffOnboardingService onboardingService,
                           StaffInvitationService invitationService,
                           StaffDashboardService dashboardService,
                           StaffDirectoryService directoryService,
                           StaffAccessService accessService,
                           StaffRoleChangeService roleChangeService,
                           StaffShiftService shiftService,
                           StaffChecklistService checklistService,
                           StaffDocumentService documentService,
                           StaffAuditHistoryService auditHistoryService,
                           StaffScopeService scope) {
        this.onboardingService = onboardingService;
        this.invitationService = invitationService;
        this.dashboardService = dashboardService;
        this.directoryService = directoryService;
        this.accessService = accessService;
        this.roleChangeService = roleChangeService;
        this.shiftService = shiftService;
        this.checklistService = checklistService;
        this.documentService = documentService;
        this.auditHistoryService = auditHistoryService;
        this.scope = scope;
    }

    // ------------------------------------------------------------------ onboarding ----

    @io.swagger.v3.oas.annotations.Operation(summary = "onboard Staff",
            description = "creates a pending staff profile in the caller's branch scope and issues a single-use staff invitation.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/onboarding")
    public ResponseEntity<ApiResponse<StaffOnboardResponse>> onboard(
            @Valid @RequestBody StaffOnboardRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                onboardingService.onboard(request), "Staff onboarding initiated", requestId));
    }

    // --------------------------------------------------------------- invitations ----

    @io.swagger.v3.oas.annotations.Operation(summary = "list Staff Invitations",
            description = "lists staff invitations for branches in the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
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

    @io.swagger.v3.oas.annotations.Operation(summary = "validate Staff Invitation",
            description = "publicly validates a staff invitation token and returns a safe preview.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/invitations/validate")
    public ResponseEntity<ApiResponse<StaffInvitationValidateResponse>> validateInvitation(
            @RequestParam String token,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.validate(token), "Invitation validated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "accept Staff Invitation",
            description = "publicly accepts a staff invitation, activating the staff login account. Single-use.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/invitations/accept")
    public ResponseEntity<ApiResponse<StaffInvitationAcceptResponse>> acceptInvitation(
            @Valid @RequestBody StaffInvitationAcceptRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.accept(request), "Invitation accepted", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Staff Invitation",
            description = "returns a single staff invitation visible in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/invitations/{id}")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> getInvitation(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.get(id), "Staff invitation retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "resend Staff Invitation",
            description = "re-issues the invitation token and re-delivers the invitation email, rate limited.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/invitations/{id}/resend")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> resendInvitation(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.resend(id), "Invitation resent", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Staff Invitation",
            description = "revokes a non-accepted staff invitation.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/invitations/{id}/revoke")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> revokeInvitation(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                invitationService.revoke(id), "Invitation revoked", requestId));
    }

    // ----------------------------------------------------------------- dashboard ----

    @io.swagger.v3.oas.annotations.Operation(summary = "Staff Dashboard",
            description = "branch-scoped staff dashboard aggregates for hospital administrators.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<StaffDashboardResponse>> dashboard(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dashboardService.dashboard(), "Staff dashboard retrieved", requestId));
    }

    // ----------------------------------------------------------------- directory ----

    @io.swagger.v3.oas.annotations.Operation(summary = "list Staff Directory",
            description = "lists staff profiles for branches in the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/directory")
    public ResponseEntity<ApiResponse<PageResponse<StaffSummaryResponse>>> listDirectory(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String accountStatus,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                directoryService.list(branchId, status, accountStatus, query, page, size),
                "Staff directory retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Staff Profile",
            description = "returns the full staff profile for a staff member in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{staffId}/profile")
    public ResponseEntity<ApiResponse<StaffProfileResponse>> getProfile(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                directoryService.getProfile(staffId), "Staff profile retrieved", requestId));
    }

    // ------------------------------------------------------------ account access ----

    @io.swagger.v3.oas.annotations.Operation(summary = "get Staff Account Access",
            description = "returns the account lifecycle state for a staff member in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{staffId}/access")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> getAccess(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.getAccess(staffId), "Staff account access retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Staff Account Status",
            description = "activates, suspends or disables a staff login account within the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{staffId}/access/status")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> updateAccountStatus(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffAccountStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.updateAccountStatus(staffId, request), "Staff account status updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "unlock Staff Account",
            description = "clears the failed-login lockout for a staff account in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{staffId}/access/unlock")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> unlock(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.unlock(staffId), "Staff account unlocked", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "send Staff Password Reset",
            description = "dispatches a password-reset email to a staff account in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{staffId}/access/password-reset")
    public ResponseEntity<ApiResponse<Void>> sendPasswordReset(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        accessService.sendPasswordReset(staffId);
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset email sent", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "revoke Staff Sessions",
            description = "revokes every active session for a staff account in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{staffId}/access/revoke-sessions")
    public ResponseEntity<ApiResponse<StaffAccountAccessResponse>> revokeSessions(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessService.revokeSessions(staffId), "Staff sessions revoked", requestId));
    }

    // --------------------------------------------------------------------- roles ----

    @io.swagger.v3.oas.annotations.Operation(summary = "list Staff Role Options",
            description = "lists the assignable non-privileged staff roles.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/roles/options")
    public ResponseEntity<ApiResponse<List<StaffRoleOption>>> listRoleOptions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleChangeService.listRoleOptions(), "Staff role options retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "change Staff Role",
            description = "re-provisions the staff role within the caller's scope. Privileged roles are rejected.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{staffId}/role")
    public ResponseEntity<ApiResponse<List<StaffRoleOption>>> changeRole(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffRoleChangeRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                roleChangeService.changeRole(staffId, request), "Staff role changed", requestId));
    }

    // -------------------------------------------------------------------- shifts ----

    @io.swagger.v3.oas.annotations.Operation(summary = "list Shift Definitions",
            description = "lists shift definitions for a branch in the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/shifts/definitions")
    public ResponseEntity<ApiResponse<List<ShiftDefinitionResponse>>> listDefinitions(
            @RequestParam(required = false) UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.listDefinitions(branchId), "Shift definitions retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "create Shift Definition",
            description = "creates a shift definition for a branch in the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/shifts/definitions")
    public ResponseEntity<ApiResponse<ShiftDefinitionResponse>> createDefinition(
            @RequestParam UUID branchId,
            @Valid @RequestBody ShiftDefinitionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                shiftService.createDefinition(branchId, request), "Shift definition created", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Shift Definition",
            description = "updates a shift definition in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/shifts/definitions/{definitionId}")
    public ResponseEntity<ApiResponse<ShiftDefinitionResponse>> updateDefinition(
            @PathVariable UUID definitionId,
            @Valid @RequestBody ShiftDefinitionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.updateDefinition(definitionId, request), "Shift definition updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "deactivate Shift Definition",
            description = "deactivates a shift definition in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/shifts/definitions/{definitionId}/deactivate")
    public ResponseEntity<ApiResponse<ShiftDefinitionResponse>> deactivateDefinition(
            @PathVariable UUID definitionId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.deactivateDefinition(definitionId), "Shift definition deactivated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "assign Staff Shift",
            description = "assigns a staff member to a shift for a branch in the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/shifts/assignments")
    public ResponseEntity<ApiResponse<StaffShiftResponse>> assignShift(
            @RequestParam UUID branchId,
            @Valid @RequestBody StaffShiftAssignRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                shiftService.assign(branchId, request), "Staff shift assigned", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Staff Shift",
            description = "updates a staff shift assignment in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/shifts/assignments/{shiftId}")
    public ResponseEntity<ApiResponse<StaffShiftResponse>> updateShift(
            @PathVariable UUID shiftId,
            @Valid @RequestBody StaffShiftUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.update(shiftId, request), "Staff shift updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Staff Shift",
            description = "cancels a staff shift assignment in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/shifts/assignments/{shiftId}/cancel")
    public ResponseEntity<ApiResponse<StaffShiftResponse>> cancelShift(
            @PathVariable UUID shiftId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.cancel(shiftId), "Staff shift cancelled", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "Staff Week Schedule",
            description = "returns the weekly shift schedule for a branch in the caller's scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/shifts/week-schedule")
    public ResponseEntity<ApiResponse<StaffWeekScheduleResponse>> weekSchedule(
            @RequestParam(required = false) UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                shiftService.weekSchedule(branchId, weekStart), "Staff week schedule retrieved", requestId));
    }

    // ----------------------------------------------------------------- checklist ----

    @io.swagger.v3.oas.annotations.Operation(summary = "get Staff Onboarding Checklist",
            description = "returns the onboarding checklist for a staff member in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{staffId}/checklist")
    public ResponseEntity<ApiResponse<StaffChecklistResponse>> getChecklist(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                checklistService.get(staffId), "Staff checklist retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "update Staff Onboarding Checklist",
            description = "updates manual checklist checkpoints for a staff member in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{staffId}/checklist")
    public ResponseEntity<ApiResponse<StaffChecklistResponse>> updateChecklist(
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffChecklistUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                checklistService.update(staffId, request), "Staff checklist updated", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "Staff Onboarding Summary",
            description = "returns the derived onboarding progress summary for a staff member in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{staffId}/onboarding-summary")
    public ResponseEntity<ApiResponse<StaffProfileResponse.OnboardingSummary>> onboardingSummary(
            @PathVariable UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                checklistService.summary(scope.requireStaff(staffId)), "Onboarding summary retrieved", requestId));
    }

    // ----------------------------------------------------------------- documents ----

    @io.swagger.v3.oas.annotations.Operation(summary = "upload Staff Document metadata",
            description = "registers staff document metadata for an uploaded document in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/documents")
    public ResponseEntity<ApiResponse<StaffDocumentResponse>> uploadDocument(
            @Valid @RequestBody StaffDocumentUploadRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                documentService.upload(request), "Staff document registered", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Staff Documents",
            description = "lists staff document metadata for a staff member in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/documents")
    public ResponseEntity<ApiResponse<List<StaffDocumentResponse>>> listDocuments(
            @RequestParam UUID staffId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                documentService.list(staffId), "Staff documents retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "verify Staff Document",
            description = "records the verification decision for staff document metadata in scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/documents/{metadataId}/verify")
    public ResponseEntity<ApiResponse<StaffDocumentResponse>> verifyDocument(
            @PathVariable UUID metadataId,
            @Valid @RequestBody StaffDocumentVerifyRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                documentService.verify(metadataId, request), "Staff document verified", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "delete Staff Document metadata",
            description = "removes staff document metadata in the caller's branch scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/documents/{metadataId}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable UUID metadataId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        documentService.delete(metadataId);
        return ResponseEntity.ok(ApiResponse.success(null, "Staff document removed", requestId));
    }

    // --------------------------------------------------------------------- audit ----

    @io.swagger.v3.oas.annotations.Operation(summary = "Staff Audit History",
            description = "returns the paginated staff audit history visible to the caller (STAFF_AUDIT_VIEW).")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/audit")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> auditHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                auditHistoryService.history(page, size), "Staff audit history retrieved", requestId));
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "recent Staff Audit events",
            description = "returns the most recent staff audit events visible to the caller.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/audit/recent")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> recentAudit(
            @RequestParam(defaultValue = "10") int limit,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                auditHistoryService.recent(limit), "Recent staff activity retrieved", requestId));
    }
}
