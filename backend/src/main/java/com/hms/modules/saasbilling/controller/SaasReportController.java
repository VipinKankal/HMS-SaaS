package com.hms.modules.saasbilling.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.saasbilling.dto.response.SaasReportSummary;
import com.hms.modules.saasbilling.service.SaasReportService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "SaaS Billing")
@RestController
@RequestMapping("/api/v1/saas/reports")
public class SaasReportController {

    private final SaasReportService service;

    public SaasReportController(SaasReportService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "subscriptions Saas Report", description = "subscriptions Saas Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/subscriptions")
    public ResponseEntity<ApiResponse<SaasReportSummary>> subscriptions(
            @RequestParam(required = false) UUID companyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.subscriptions(companyId), "SaaS subscriptions report generated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "invoices Saas Report", description = "invoices Saas Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<SaasReportSummary>> invoices(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.invoices(companyId, status), "SaaS invoices report generated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "payments Saas Report", description = "payments Saas Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<SaasReportSummary>> payments(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.payments(companyId, status), "SaaS payments report generated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "outstanding Saas Report", description = "outstanding Saas Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/outstanding")
    public ResponseEntity<ApiResponse<SaasReportSummary>> outstanding(
            @RequestParam(required = false) UUID companyId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.outstanding(companyId), "SaaS outstanding report generated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "refunds Saas Report", description = "refunds Saas Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/refunds")
    public ResponseEntity<ApiResponse<SaasReportSummary>> refunds(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.refunds(companyId, status), "SaaS refunds report generated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "coupons Saas Report", description = "coupons Saas Report. Subject to service authorization, tenant scope and subscription feature checks.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/coupons")
    public ResponseEntity<ApiResponse<SaasReportSummary>> coupons(
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.coupons(companyId, status), "SaaS coupons report generated", requestId));
    }
}
