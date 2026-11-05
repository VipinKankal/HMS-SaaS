package com.hms.modules.onboarding.controller;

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

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.onboarding.dto.request.BranchOnboardingCreateRequest;
import com.hms.modules.onboarding.dto.request.BranchClientInterestRequest;
import com.hms.modules.onboarding.dto.request.BranchPaymentSubmissionRequest;
import com.hms.modules.onboarding.dto.request.BranchPaymentVerificationRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitCompletionRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitScheduleRequest;
import com.hms.modules.onboarding.dto.request.BranchOwnerPlanDecisionRequest;
import com.hms.modules.onboarding.dto.request.BranchRequestRejectRequest;
import com.hms.modules.onboarding.dto.request.BranchOnboardingInvitationRequest;
import com.hms.modules.onboarding.dto.response.BranchOnboardingInvitationStatusResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingPaymentResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.dto.response.PlanRecommendationOption;
import com.hms.modules.onboarding.service.BranchOnboardingService;

/**
 * FLOW-03 Hospital Owner branch onboarding endpoints. All endpoints require
 * the HOSPITAL_OWNER role and are scoped to the caller's organization.
 */
@io.swagger.v3.oas.annotations.tags.Tag(name = "onboarding")
@RestController
@RequestMapping("/api/v1/owner/onboarding")
public class BranchOnboardingController {

    private final BranchOnboardingService service;

    public BranchOnboardingController(BranchOnboardingService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Branch Onboarding", description = "create Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> create(
            @Valid @RequestBody BranchOnboardingCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Branch onboarding created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Branch Onboarding", description = "list Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<List<BranchOnboardingResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status), "Branch onboardings retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "review Queue Branch Onboarding", description = "review Queue Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/review-queue")
    public ResponseEntity<ApiResponse<List<BranchOnboardingResponse>>> reviewQueue(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listPendingApprovals(), "Pending branch requests retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "management List Branch Onboarding", description = "management List Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/management")
    public ResponseEntity<ApiResponse<List<BranchOnboardingResponse>>> managementList(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listForManagement(), "Branch management records retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "management Get Branch Onboarding", description = "management Get Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/management/{id}")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> managementGet(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.getForManagement(id), "Branch management record retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "recommended Plans Branch Onboarding", description = "recommended Plans Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/management/{id}/recommended-plans")
    public ResponseEntity<ApiResponse<List<PlanRecommendationOption>>> recommendedPlans(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.getRecommendationPlans(id), "Recommendation plans loaded", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "schedule Visit Branch Onboarding", description = "schedule Visit Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/schedule-visit")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> scheduleVisit(
            @PathVariable UUID id, @Valid @RequestBody BranchVisitScheduleRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.scheduleVisit(id, request.visitDate(), request.notes(), request.assignedVerificationPerson()),
                "Branch setup visit scheduled", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "complete Visit Branch Onboarding", description = "complete Visit Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/complete-visit")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> completeVisit(
            @PathVariable UUID id, @Valid @RequestBody BranchVisitCompletionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.completeVisit(id, request),
                "Branch setup visit completed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "confirm Plan Recommendation Branch Onboarding", description = "confirm Plan Recommendation Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/plan-recommendation/confirm")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> confirmPlanRecommendation(
            @PathVariable UUID id, @RequestParam boolean accepted,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.confirmRecommendedPlan(id, accepted),
                accepted ? "Recommended plan accepted" : "Recommended plan declined", requestId));
    }
    @PostMapping("/{id}/plan-recommendation/decision")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> planDecision(
            @PathVariable UUID id, @Valid @RequestBody BranchOwnerPlanDecisionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.decideRecommendedPlan(id, request), "Plan decision saved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "submit Payment Branch Onboarding", description = "submit Payment Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/submit-payment")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> submitPayment(@PathVariable UUID id,
            @Valid @RequestBody BranchPaymentSubmissionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.submitPayment(id, request), "Payment proof submitted", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "verify Payment Branch Onboarding", description = "verify Payment Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/management/{id}/verify-payment")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> verifyPayment(@PathVariable UUID id,
            @Valid @RequestBody BranchPaymentVerificationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.verifyPayment(id, request), "Payment verification saved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "client Interest Branch Onboarding", description = "client Interest Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/management/{id}/client-interest")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> clientInterest(@PathVariable UUID id,
            @Valid @RequestBody BranchClientInterestRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.updateClientInterest(id, request), "Client interest saved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "activate Branch Onboarding", description = "activate Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> activate(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.activate(id), "Branch activated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "approve Branch Onboarding", description = "approve Branch Onboarding. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> approve(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.approve(id), "Branch request approved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "reject Branch Onboarding", description = "reject Branch Onboarding. Service authorization checks include SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> reject(
            @PathVariable UUID id,
            @Valid @RequestBody BranchRequestRejectRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.reject(id, request.reason()), "Branch request rejected", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Branch Onboarding", description = "get Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Branch onboarding retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "initiate Payment Branch Onboarding", description = "initiate Payment Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/{id}/payment")
    public ResponseEntity<ApiResponse<BranchOnboardingPaymentResponse>> initiatePayment(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.initiatePayment(id), "Payment initiated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "send Invitation Branch Onboarding", description = "send Invitation Branch Onboarding. Service authorization checks include HOSPITAL_OWNER, SUPER_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/invitation")
    public ResponseEntity<ApiResponse<BranchOnboardingInvitationStatusResponse>> sendInvitation(
            @PathVariable UUID id, @Valid @RequestBody BranchOnboardingInvitationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.sendInvitation(id, request.email()), "Invitation sent", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Invitation Status Branch Onboarding", description = "get Invitation Status Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}/invitation")
    public ResponseEntity<ApiResponse<BranchOnboardingInvitationStatusResponse>> getInvitationStatus(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getInvitationStatus(id), "Invitation status retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Branch Onboarding", description = "cancel Branch Onboarding. Service authorization checks include HOSPITAL_OWNER. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Onboarding cancelled", requestId));
    }
}
