package com.hms.modules.ipd.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.ipd.service.IpdFinancialService;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.security.AuthorizationService;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admissions/{admissionId}/billing")
@io.swagger.v3.oas.annotations.tags.Tag(name="Inpatient Care")
public class IpdBillingController {
    private final IpdBillingService billing;
    private final IpdFinancialService finance;
    public IpdBillingController(IpdBillingService billing,IpdFinancialService finance) {this.billing=billing;this.finance=finance;}
    @GetMapping("/preview")
    @io.swagger.v3.oas.annotations.Operation(summary="Preview locked admission and rolling accommodation charges", description="Preview locked admission and rolling accommodation charges. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object preview(@PathVariable UUID admissionId) {return ApiResponse.success(billing.preview(admissionId),"IPD billing preview",null);}
    @PostMapping("/charges")
    @io.swagger.v3.oas.annotations.Operation(summary="Idempotently post final IPD charges from immutable snapshots", description="Idempotently post final IPD charges from immutable snapshots. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object charges(@PathVariable UUID admissionId) {return ApiResponse.success(billing.postCharges(admissionId),"IPD charges",null);}
    @GetMapping("/reconciliation")
    @io.swagger.v3.oas.annotations.Operation(summary="Reconcile admission charges, invoices, payments and refunds", description="Reconcile admission charges, invoices, payments and refunds. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object reconciliation(@PathVariable UUID admissionId) {return ApiResponse.success(billing.reconciliation(admissionId),"Reconciliation",null);}
    @GetMapping("/ledger")
    @io.swagger.v3.oas.annotations.Operation(summary="Read admission deposit and adjustment ledger", description="Read admission deposit and adjustment ledger. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object ledger(@PathVariable UUID admissionId) {return ApiResponse.success(finance.ledger(admissionId),"Financial ledger",null);}
    @PostMapping("/ledger")
    @io.swagger.v3.oas.annotations.Operation(summary="Record authorized idempotent deposit, note or financial exception", description="Record authorized idempotent deposit, note or financial exception. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object entry(@PathVariable UUID admissionId,@RequestBody IpdFinancialService.Entry entry) {return ApiResponse.success(finance.entry(admissionId,entry),"Financial entry recorded",null);}
    @GetMapping("/payers")
    @io.swagger.v3.oas.annotations.Operation(summary="Read insurance and TPA authorization history", description="Read insurance and TPA authorization history. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object payers(@PathVariable UUID admissionId) {return ApiResponse.success(finance.payers(admissionId),"Payer history",null);}
    @PostMapping("/payers")
    @io.swagger.v3.oas.annotations.Operation(summary="Record Owner-approved payer authorization and co-pay", description="Record Owner-approved payer authorization and co-pay. Requires authenticated hospital and branch scope with service-level role or permission authorization.")
    public Object payer(@PathVariable UUID admissionId,@RequestBody IpdFinancialService.Payer payer) {return ApiResponse.success(finance.payer(admissionId,payer),"Payer authorization",null);}
}
