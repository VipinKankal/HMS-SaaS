package com.hms.roles.superadmin.onboarding;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.onboarding.dto.request.BranchVisitCompletionRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitScheduleRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitWaiverRequest;
import com.hms.modules.onboarding.dto.request.BranchPlanRecommendationRequest;
import com.hms.modules.onboarding.dto.request.BranchOnboardingInvitationRequest;
import com.hms.modules.onboarding.dto.response.BranchOnboardingInvitationStatusResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.service.BranchOnboardingService;

@RestController
@RequestMapping("/api/v1/super-admin/onboarding/{id}")
public class SuperAdminOnboardingController {
    private final BranchOnboardingService service;

    public SuperAdminOnboardingController(BranchOnboardingService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity
                .ok(ApiResponse.success(service.getForManagement(id), "Branch onboarding retrieved", requestId));
    }

    @PostMapping("/schedule-visit")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> scheduleVisit(
            @PathVariable UUID id, @Valid @RequestBody BranchVisitScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.scheduleVisit(id, request.visitDate(), request.notes(), request.assignedVerificationPerson()),
                "Branch setup visit scheduled", requestId));
    }

    @PostMapping("/waiver")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> authorizeWaiver(
            @PathVariable UUID id, @Valid @RequestBody BranchVisitWaiverRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.authorizeVisitWaiver(id, request.reason()),
                "Authorized visit waiver saved", requestId));
    }

    @PostMapping("/complete-visit")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> completeVisit(
            @PathVariable UUID id, @Valid @RequestBody BranchVisitCompletionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.completeVisit(id, request),
                "Branch setup visit completed", requestId));
    }

    @PostMapping("/plan-recommendation")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> recommendPlan(
            @PathVariable UUID id, @Valid @RequestBody BranchPlanRecommendationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity
                .ok(ApiResponse.success(service.recommendPlan(id, request), "Plan recommendation saved", requestId));
    }

    @PostMapping("/authorize")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> authorize(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.activate(id), "Branch authorized", requestId));
    }

    @PostMapping("/invitation")
    public ResponseEntity<ApiResponse<BranchOnboardingInvitationStatusResponse>> invitation(
            @PathVariable UUID id, @Valid @RequestBody BranchOnboardingInvitationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.sendInvitationAsSuperAdmin(id, request.email()),
                "Invitation sent", requestId));
    }
}
