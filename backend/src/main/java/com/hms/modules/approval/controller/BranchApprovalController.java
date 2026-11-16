package com.hms.modules.approval.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.onboarding.dto.request.BranchVisitCompletionRequest;
import com.hms.modules.onboarding.dto.request.BranchOwnerPlanDecisionRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitScheduleRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitWaiverRequest;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.onboarding.service.BranchOnboardingService;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.dto.response.SubscriptionResponse;
import com.hms.security.AuthorizationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/branches/{branchId}")
public class BranchApprovalController {

    private final BranchOnboardingService onboardingService;
    private final BranchOnboardingRepository onboardingRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final AuthorizationService authorization;

    public BranchApprovalController(BranchOnboardingService onboardingService,
                                    BranchOnboardingRepository onboardingRepository,
                                    SubscriptionRepository subscriptionRepository,
                                    AuthorizationService authorization) {
        this.onboardingService = onboardingService;
        this.onboardingRepository = onboardingRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.authorization = authorization;
    }

    @PostMapping("/site-visit")
    @Transactional
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> scheduleSiteVisit(
            @PathVariable UUID branchId,
            @Valid @RequestBody BranchVisitScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var onboarding = onboardingRepository.findByBranchId(branchId).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Branch setup not found for branch: " + branchId));
        var result = onboardingService.scheduleVisit(
                onboarding.getId(),
                request.visitDate(),
                request.notes(),
                request.assignedVerificationPerson());
        return ResponseEntity.ok(ApiResponse.success(result, "Site visit scheduled", requestId));
    }

    @PostMapping("/visit-waiver")
    @Transactional
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> authorizeVisitWaiver(
            @PathVariable UUID branchId,
            @Valid @RequestBody BranchVisitWaiverRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var onboarding = onboardingRepository.findByBranchId(branchId).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Branch setup not found for branch: " + branchId));
        var result = onboardingService.authorizeVisitWaiver(onboarding.getId(), request.reason());
        return ResponseEntity.ok(ApiResponse.success(result, "Visit waiver authorized", requestId));
    }

    @PostMapping("/visit-complete")
    @Transactional
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> completeSiteVisit(
            @PathVariable UUID branchId,
            @Valid @RequestBody BranchVisitCompletionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var onboarding = onboardingRepository.findByBranchId(branchId).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Branch setup not found for branch: " + branchId));
        var result = onboardingService.completeVisit(onboarding.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(result, "Site visit completed", requestId));
    }

    @PostMapping("/owner-confirmation")
    @Transactional
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> ownerConfirmation(
            @PathVariable UUID branchId,
            @Valid @RequestBody BranchOwnerPlanDecisionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var onboarding = onboardingRepository.findByBranchId(branchId).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Branch setup not found for branch: " + branchId));
        var result = onboardingService.decideRecommendedPlan(onboarding.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(result, "Owner confirmation recorded", requestId));
    }

    @PostMapping("/authorize")
    @Transactional
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> authorizeBranch(
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var onboarding = onboardingRepository.findByBranchId(branchId).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Branch setup not found for branch: " + branchId));
        var result = onboardingService.approve(onboarding.getId());
        return ResponseEntity.ok(ApiResponse.success(result, "Branch authorized", requestId));
    }

    @GetMapping("/subscription")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> getSubscription(
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var sub = subscriptionRepository.findFirstByBranchIdAndStatusIn(branchId, List.of("PENDING", "ACTIVE"))
                .orElseThrow(() -> new IllegalArgumentException("No subscription found for branch: " + branchId));
        SubscriptionResponse response = new SubscriptionResponse(
                sub.getId(), sub.getCode(), sub.getOrganizationId(), sub.getBranchId(),
                sub.getPlanId(), sub.getStatus(), sub.getStartAt(), sub.getTrialEndAt(),
                sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd(), sub.getCancelledAt(),
                sub.getExpiredAt(), sub.getPriceSnapshot(), sub.getCurrencyCode(),
                sub.getCreatedAt(), sub.getUpdatedAt(),
                sub.getActivationRequestedAt(), sub.getActivationRequestedBy()
        );
        return ResponseEntity.ok(ApiResponse.success(response, "Subscription retrieved", requestId));
    }
}
