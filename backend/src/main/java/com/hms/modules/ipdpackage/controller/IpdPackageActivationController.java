package com.hms.modules.ipdpackage.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.ipdpackage.service.IpdPackageActivationService;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@io.swagger.v3.oas.annotations.tags.Tag(name="IPD Package Activation")
public class IpdPackageActivationController {
    private final IpdPackageActivationService service;
    private final com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage deliveries;
    public IpdPackageActivationController(IpdPackageActivationService service,com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage deliveries) {this.service=service;this.deliveries=deliveries;}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/service-delivery")
    @io.swagger.v3.oas.annotations.Operation(summary="Authorized clinical staff confirms actual package service delivery time", description="Authorized clinical staff confirms actual package service delivery time. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object delivery(@PathVariable UUID admissionId,@RequestBody com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage.Delivery request) {return ApiResponse.success(deliveries.confirm(admissionId,request),"Service delivery confirmed",null);}
    public record Reason(String reason) {}
    @PostMapping("/api/v1/owner/ipd-pricing/package-coverage")
    @io.swagger.v3.oas.annotations.Operation(summary="Validate structured package coverage without inferring free text", description="Validate structured package coverage without inferring free text. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object coverage(@RequestBody IpdPackageActivationService.Coverage request) {return ApiResponse.success(service.coverage(request),"Coverage validated",null);}
    @GetMapping("/api/v1/owner/ipd-pricing/package-coverage/{packageId}")
    @io.swagger.v3.oas.annotations.Operation(summary="Read structured package coverage history", description="Read structured package coverage history. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object coverageHistory(@PathVariable UUID packageId) {return ApiResponse.success(service.coverages(packageId),"Coverage history",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/{packageId}/clinical-confirmation")
    @io.swagger.v3.oas.annotations.Operation(summary="Doctor confirms clinical package eligibility", description="Doctor confirms clinical package eligibility. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object clinical(@PathVariable UUID admissionId,@PathVariable UUID packageId,@RequestBody Reason request) {return ApiResponse.success(service.clinical(admissionId,packageId,request.reason()),"Clinical eligibility",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/{packageId}/preview")
    @io.swagger.v3.oas.annotations.Operation(summary="Preview published package price and validated coverage", description="Preview published package price and validated coverage. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object preview(@PathVariable UUID admissionId,@PathVariable UUID packageId) {return ApiResponse.success(service.preview(admissionId,packageId),"Package preview",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages")
    @io.swagger.v3.oas.annotations.Operation(summary="Read immutable admission package activations", description="Read immutable admission package activations. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object list(@PathVariable UUID admissionId) {return ApiResponse.success(service.activations(admissionId),"Package activations",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/clinical-confirmations")
    @io.swagger.v3.oas.annotations.Operation(summary="Read authorized package clinical eligibility confirmations", description="Read authorized package clinical eligibility confirmations. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object confirmations(@PathVariable UUID admissionId) {return ApiResponse.success(service.clinicalConfirmations(admissionId),"Clinical confirmations",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests")
    @io.swagger.v3.oas.annotations.Operation(summary="Read package cancellation and conversion request decisions", description="Read package cancellation and conversion request decisions. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object adjustments(@PathVariable UUID admissionId) {return ApiResponse.success(service.adjustments(admissionId),"Package adjustment history",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/activate")
    @io.swagger.v3.oas.annotations.Operation(summary="Activate a clinically eligible package at authoritative server time", description="Activate a clinically eligible package at authoritative server time. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object activate(@PathVariable UUID admissionId,@RequestBody IpdPackageActivationService.Activation request) {return ApiResponse.success(service.activate(admissionId,request),"Package activated",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/{activationId}/adjustment-requests")
    @io.swagger.v3.oas.annotations.Operation(summary="Request controlled package cancellation or conversion", description="Request controlled package cancellation or conversion. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object adjustment(@PathVariable UUID admissionId,@PathVariable UUID activationId,@RequestBody IpdPackageActivationService.Adjustment request) {return ApiResponse.success(service.requestAdjustment(admissionId,activationId,request),"Package adjustment requested",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests/{requestId}/reject")
    @io.swagger.v3.oas.annotations.Operation(summary="Owner rejects a package financial adjustment", description="Owner rejects a package financial adjustment. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object reject(@PathVariable UUID admissionId,@PathVariable UUID requestId,@RequestBody Reason request) {return ApiResponse.success(service.reject(admissionId,requestId,request.reason()),"Package adjustment rejected",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests/{requestId}/preview")
    @io.swagger.v3.oas.annotations.Operation(summary="Reconcile historical delivered package benefits before Owner decision", description="Reconcile historical delivered package benefits before Owner decision. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object adjustmentPreview(@PathVariable UUID admissionId,@PathVariable UUID requestId) {return ApiResponse.success(service.adjustmentPreview(admissionId,requestId),"Package reconciliation preview",null);}
    public record Approval(java.math.BigDecimal confirmedAdjustment,String reason) {}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests/{requestId}/approve")
    @io.swagger.v3.oas.annotations.Operation(summary="Owner approves reconciled cancellation using append-only financial notes", description="Owner approves reconciled cancellation using append-only financial notes. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object approve(@PathVariable UUID admissionId,@PathVariable UUID requestId,@RequestBody Approval approval) {return ApiResponse.success(service.approve(admissionId,requestId,approval.confirmedAdjustment(),approval.reason()),"Package cancellation approved",null);}
}
