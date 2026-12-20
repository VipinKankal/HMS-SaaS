package com.hms.modules.ipd.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.ipd.service.IpdFinancialService;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admissions/{admissionId}/billing")
public class IpdBillingController {
    private final IpdBillingService billing;
    private final IpdFinancialService finance;
    public IpdBillingController(IpdBillingService billing,IpdFinancialService finance) {this.billing=billing;this.finance=finance;}
    @GetMapping("/preview")
    public Object preview(@PathVariable UUID admissionId) {return ApiResponse.success(billing.preview(admissionId),"IPD billing preview",null);}
    @PostMapping("/accrue")
    public Object accrue(@PathVariable UUID admissionId) {return ApiResponse.success(billing.accrueCharges(admissionId),"Accrued IPD charges posted",null);}
    @PostMapping("/charges")
    public Object charges(@PathVariable UUID admissionId) {return ApiResponse.success(billing.postCharges(admissionId),"IPD charges",null);}
    @GetMapping("/reconciliation")
    public Object reconciliation(@PathVariable UUID admissionId) {return ApiResponse.success(billing.reconciliation(admissionId),"Reconciliation",null);}
    @GetMapping("/bed-stay-rates")
    public Object bedStayRates(@PathVariable UUID admissionId) {return ApiResponse.success(billing.bedStayRates(admissionId),"Bed stay rates",null);}
    @GetMapping("/ledger")
    public Object ledger(@PathVariable UUID admissionId) {return ApiResponse.success(finance.ledger(admissionId),"Financial ledger",null);}
    @PostMapping("/ledger")
    public Object entry(@PathVariable UUID admissionId,@RequestBody IpdFinancialService.Entry entry) {return ApiResponse.success(finance.entry(admissionId,entry),"Financial entry recorded",null);}
    @GetMapping("/payers")
    public Object payers(@PathVariable UUID admissionId) {return ApiResponse.success(finance.payers(admissionId),"Payer history",null);}
    @PostMapping("/payers")
    public Object payer(@PathVariable UUID admissionId,@RequestBody IpdFinancialService.Payer payer) {return ApiResponse.success(finance.payer(admissionId,payer),"Payer authorization",null);}
}
