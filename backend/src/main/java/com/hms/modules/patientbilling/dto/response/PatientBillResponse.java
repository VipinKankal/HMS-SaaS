package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PatientBillResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        String billNumber,
        String status,
        BigDecimal grossAmount,
        BigDecimal discountAmount,
        BigDecimal taxableAmount,
        BigDecimal taxAmount,
        BigDecimal roundOff,
        BigDecimal grandTotal,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        BigDecimal creditBalance,
        Instant issuedAt,
        List<PatientBillItemResponse> items,
        List<PatientDiscountResponse> discounts,
        List<PatientTaxRecordResponse> taxes,
        Instant createdAt,
        Instant updatedAt,
        String department
) {
    public PatientBillResponse(
            UUID id, UUID organizationId, UUID branchId, UUID patientId, String billNumber, String status,
            BigDecimal grossAmount, BigDecimal discountAmount, BigDecimal taxableAmount, BigDecimal taxAmount,
            BigDecimal roundOff, BigDecimal grandTotal, BigDecimal paidAmount, BigDecimal outstandingAmount,
            BigDecimal creditBalance, Instant issuedAt, List<PatientBillItemResponse> items,
            List<PatientDiscountResponse> discounts, List<PatientTaxRecordResponse> taxes,
            Instant createdAt, Instant updatedAt) {
        this(id, organizationId, branchId, patientId, billNumber, status, grossAmount, discountAmount,
                taxableAmount, taxAmount, roundOff, grandTotal, paidAmount, outstandingAmount,
                creditBalance, issuedAt, items, discounts, taxes, createdAt, updatedAt, null);
    }
}