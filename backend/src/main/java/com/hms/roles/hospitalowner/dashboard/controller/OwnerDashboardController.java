package com.hms.roles.hospitalowner.dashboard.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerAlertsResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerDashboardResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerReportResponse;
import com.hms.roles.hospitalowner.dashboard.service.OwnerDashboardService;
import com.hms.modules.subscription.dto.response.OwnerSubscriptionResponse;
import com.hms.roles.superadmin.plans.dto.PlanResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
@RestController
@RequestMapping("/api/v1/owner")
public class OwnerDashboardController {

    private final OwnerDashboardService service;

    @org.springframework.web.bind.annotation.PutMapping("/organization")
    public ResponseEntity<ApiResponse<OwnerOrganizationResponse>> updateOrganization(
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
            com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.updateOrganization(request), "Organization updated", requestId));
    }

    public OwnerDashboardController(OwnerDashboardService service) {
        this.service = service;
    }
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<OwnerDashboardResponse>> dashboard(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getDashboard(), "Dashboard loaded", requestId));
    }
    @GetMapping("/organization")
    public ResponseEntity<ApiResponse<OwnerOrganizationResponse>> organization(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getOrganization(), "Organization loaded", requestId));
    }
    @GetMapping("/subscriptions")
    public ResponseEntity<ApiResponse<List<OwnerSubscriptionResponse>>> subscriptions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getSubscriptions(), "Subscriptions loaded", requestId));
    }
    @GetMapping("/available-branch-plans")
    public ResponseEntity<ApiResponse<List<PlanResponse>>> availableBranchPlans(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.getAvailableBranchPlans(), "Available branch plans loaded", requestId));
    }
    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<OwnerReportResponse>> reports(
            @RequestParam(required = false) String periodStart,
            @RequestParam(required = false) String periodEnd,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getReports(periodStart, periodEnd), "Reports loaded", requestId));
    }
    @GetMapping("/alerts")
    public ResponseEntity<ApiResponse<OwnerAlertsResponse>> alerts(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getAlerts(), "Alerts loaded", requestId));
    }

}
