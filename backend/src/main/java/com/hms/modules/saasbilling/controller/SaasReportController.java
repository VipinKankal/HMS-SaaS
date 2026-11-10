package com.hms.modules.saasbilling.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.saasbilling.dto.response.SaasReportSummary;
import com.hms.modules.saasbilling.service.SaasReportService;
@RestController
@RequestMapping("/api/v1/saas/reports")
public class SaasReportController {

    private final SaasReportService service;

    public SaasReportController(SaasReportService service) {
        this.service = service;
    }
    @GetMapping("/subscriptions")
    public ResponseEntity<ApiResponse<SaasReportSummary>> subscriptions(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.subscriptions(), "SaaS subscriptions report generated", requestId));
    }
    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<SaasReportSummary>> invoices(
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.invoices(status), "SaaS invoices report generated", requestId));
    }
    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<SaasReportSummary>> payments(
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.payments(status), "SaaS payments report generated", requestId));
    }
    @GetMapping("/outstanding")
    public ResponseEntity<ApiResponse<SaasReportSummary>> outstanding(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.outstanding(), "SaaS outstanding report generated", requestId));
    }
    @GetMapping("/refunds")
    public ResponseEntity<ApiResponse<SaasReportSummary>> refunds(
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.refunds(status), "SaaS refunds report generated", requestId));
    }
    @GetMapping("/coupons")
    public ResponseEntity<ApiResponse<SaasReportSummary>> coupons(
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.coupons(status), "SaaS coupons report generated", requestId));
    }
}
