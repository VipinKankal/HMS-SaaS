package com.hms.owner.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.owner.dto.response.OwnerAlertsResponse;
import com.hms.owner.dto.response.OwnerDashboardResponse;
import com.hms.owner.dto.response.OwnerOrganizationResponse;
import com.hms.owner.dto.response.OwnerReportResponse;
import com.hms.owner.dto.response.OwnerSubscriptionResponse;
import com.hms.owner.service.OwnerDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/owner")
@Tag(name = "Hospital Owner", description = "Hospital Owner dashboard, organization, subscriptions, reports, and alerts")
public class OwnerDashboardController {

    private final OwnerDashboardService service;

    public OwnerDashboardController(OwnerDashboardService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Hospital Owner dashboard (FLOW-03 Page 01)",
            description = "Returns the Hospital Owner dashboard aggregates for the caller's organization.")
    public ResponseEntity<ApiResponse<OwnerDashboardResponse>> dashboard(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getDashboard(), "Dashboard loaded", requestId));
    }

    @GetMapping("/organization")
    @Operation(summary = "Hospital Owner organization profile (FLOW-03 Page 02)",
            description = "Returns the Hospital Owner organization profile for the caller's organization.")
    public ResponseEntity<ApiResponse<OwnerOrganizationResponse>> organization(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getOrganization(), "Organization loaded", requestId));
    }

    @GetMapping("/subscriptions")
    @Operation(summary = "Hospital Owner subscriptions (FLOW-03 Page 05)",
            description = "Returns the subscriptions across the caller's organization branches.")
    public ResponseEntity<ApiResponse<List<OwnerSubscriptionResponse>>> subscriptions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getSubscriptions(), "Subscriptions loaded", requestId));
    }

    @GetMapping("/reports")
    @Operation(summary = "Hospital Owner reports and analytics (FLOW-03 Page 08)",
            description = "Returns report and analytics aggregates for the caller's organization, optional period filters.")
    public ResponseEntity<ApiResponse<OwnerReportResponse>> reports(
            @RequestParam(required = false) String periodStart,
            @RequestParam(required = false) String periodEnd,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getReports(periodStart, periodEnd), "Reports loaded", requestId));
    }

    @GetMapping("/alerts")
    @Operation(summary = "Hospital Owner alerts and notifications (FLOW-03 Page 09)",
            description = "Returns the alerts and notifications scoped to the caller's organization.")
    public ResponseEntity<ApiResponse<OwnerAlertsResponse>> alerts(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getAlerts(), "Alerts loaded", requestId));
    }
}
