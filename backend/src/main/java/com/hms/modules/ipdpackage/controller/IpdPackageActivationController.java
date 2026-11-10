package com.hms.modules.ipdpackage.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.ipdpackage.service.IpdPackageActivationService;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
public class IpdPackageActivationController {
    private final IpdPackageActivationService service;
    private final com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage deliveries;
    public IpdPackageActivationController(IpdPackageActivationService service,com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage deliveries) {this.service=service;this.deliveries=deliveries;}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/service-delivery")
    public Object delivery(@PathVariable UUID admissionId,@RequestBody com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage.Delivery request) {return ApiResponse.success(deliveries.confirm(admissionId,request),"Service delivery confirmed",null);}
    public record Reason(String reason) {}
    @PostMapping("/api/v1/owner/ipd-pricing/package-coverage")
    public Object coverage(@RequestBody IpdPackageActivationService.Coverage request) {return ApiResponse.success(service.coverage(request),"Coverage validated",null);}
    @GetMapping("/api/v1/owner/ipd-pricing/package-coverage/{packageId}")
    public Object coverageHistory(@PathVariable UUID packageId) {return ApiResponse.success(service.coverages(packageId),"Coverage history",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/{packageId}/clinical-confirmation")
    public Object clinical(@PathVariable UUID admissionId,@PathVariable UUID packageId,@RequestBody Reason request) {return ApiResponse.success(service.clinical(admissionId,packageId,request.reason()),"Clinical eligibility",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/{packageId}/preview")
    public Object preview(@PathVariable UUID admissionId,@PathVariable UUID packageId) {return ApiResponse.success(service.preview(admissionId,packageId),"Package preview",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages")
    public Object list(@PathVariable UUID admissionId) {return ApiResponse.success(service.activations(admissionId),"Package activations",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/clinical-confirmations")
    public Object confirmations(@PathVariable UUID admissionId) {return ApiResponse.success(service.clinicalConfirmations(admissionId),"Clinical confirmations",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests")
    public Object adjustments(@PathVariable UUID admissionId) {return ApiResponse.success(service.adjustments(admissionId),"Package adjustment history",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/activate")
    public Object activate(@PathVariable UUID admissionId,@RequestBody IpdPackageActivationService.Activation request) {return ApiResponse.success(service.activate(admissionId,request),"Package activated",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/{activationId}/adjustment-requests")
    public Object adjustment(@PathVariable UUID admissionId,@PathVariable UUID activationId,@RequestBody IpdPackageActivationService.Adjustment request) {return ApiResponse.success(service.requestAdjustment(admissionId,activationId,request),"Package adjustment requested",null);}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests/{requestId}/reject")
    public Object reject(@PathVariable UUID admissionId,@PathVariable UUID requestId,@RequestBody Reason request) {return ApiResponse.success(service.reject(admissionId,requestId,request.reason()),"Package adjustment rejected",null);}
    @GetMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests/{requestId}/preview")
    public Object adjustmentPreview(@PathVariable UUID admissionId,@PathVariable UUID requestId) {return ApiResponse.success(service.adjustmentPreview(admissionId,requestId),"Package reconciliation preview",null);}
    public record Approval(java.math.BigDecimal confirmedAdjustment,String reason) {}
    @PostMapping("/api/v1/admissions/{admissionId}/packages/adjustment-requests/{requestId}/approve")
    public Object approve(@PathVariable UUID admissionId,@PathVariable UUID requestId,@RequestBody Approval approval) {return ApiResponse.success(service.approve(admissionId,requestId,approval.confirmedAdjustment(),approval.reason()),"Package cancellation approved",null);}
}
