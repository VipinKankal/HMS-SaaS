package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PatientFinancialSummaryResponse(
        UUID patientId,
        BigDecimal totalBill,
        BigDecimal totalPaid,
        BigDecimal outstandingDue,
        BigDecimal refund,
        BigDecimal advanceReceived,
        BigDecimal unappliedAdvance,
        List<DepartmentTotal> departments,
        List<Invoice> invoices,
        List<String> reconciliationDiscrepancies) {

    public record DepartmentTotal(
            String department,
            BigDecimal billedAmount,
            BigDecimal paidAmount,
            BigDecimal outstandingAmount,
            BigDecimal refundAmount) { }

    public record Invoice(
            UUID invoiceId,
            String billNumber,
            String department,
            String status,
            BigDecimal billedAmount,
            BigDecimal paidAmount,
            BigDecimal outstandingAmount,
            BigDecimal refundAmount) { }
}
