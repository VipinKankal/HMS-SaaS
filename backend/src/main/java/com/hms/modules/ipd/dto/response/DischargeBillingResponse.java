package com.hms.modules.ipd.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record DischargeBillingResponse(
        String status,
        BigDecimal totalIpdBill,
        BigDecimal totalPaid,
        BigDecimal outstandingAmount,
        String paymentStatus,
        String settlementStatus,
        String reason,
        BigDecimal totalPatientBill,
        BigDecimal totalRefund,
        BigDecimal advanceReceived,
        BigDecimal unappliedAdvance,
        List<DischargeDepartmentBalance> departmentBalances,
        List<DischargeInvoiceBalance> outstandingInvoices
) { }
