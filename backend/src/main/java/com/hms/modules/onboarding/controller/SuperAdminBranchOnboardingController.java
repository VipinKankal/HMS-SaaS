package com.hms.modules.onboarding.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.onboarding.dto.request.*;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.dto.response.PlanRecommendationOption;
import com.hms.modules.onboarding.service.BranchOnboardingService;

/** Real-record adapter used by the existing Super Admin branch-request UI. */
@RestController
@RequestMapping("/api/v1/super-admin/onboarding")
public class SuperAdminBranchOnboardingController {
    private final BranchOnboardingService service;

    public SuperAdminBranchOnboardingController(BranchOnboardingService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BranchOnboardingResponse>>> list(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.listPendingApprovals(), "Pending branch requests retrieved", requestId));
    }

    @GetMapping("/{id}/recommendation-plans")
    public ResponseEntity<ApiResponse<List<PlanRecommendationOption>>> recommendationPlans(@PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.getRecommendationPlans(id), "Subscription plans retrieved", requestId));
    }

    @PostMapping("/{id}/schedule-site-visit")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> scheduleVisit(@PathVariable UUID id,
            @Valid @RequestBody SiteVisitScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.scheduleSiteVisit(id, request.personName(), request.visitDate(), request.visitTime()),
                "Site visit scheduled", requestId));
    }

    @PostMapping("/{id}/custom-plan")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> customPlan(@PathVariable UUID id,
            @Valid @RequestBody SiteVisitCustomPlanRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.saveSiteVisitCustomPlan(id, request),
                "Visit-specific custom plan saved", requestId));
    }

    @PostMapping("/{id}/submit-site-visit")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> submitSiteVisit(@PathVariable UUID id,
            @Valid @RequestBody SiteVisitReportSubmissionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.submitSiteVisitReport(id, request),
                "Site Visit report and recommendation submitted", requestId));
    }

    @PostMapping("/branch-registration")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> registerBranch(
            @Valid @RequestBody SuperAdminBranchRegistrationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.registerBranchForSuperAdmin(request), "Branch registered", requestId));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> approve(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(service.approve(id), "Branch authorized", null));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> reject(@PathVariable UUID id,
            @Valid @RequestBody BranchRequestRejectRequest request) {
        return ResponseEntity.ok(ApiResponse.success(service.reject(id, request.reason()), "Branch request rejected", null));
    }
}
