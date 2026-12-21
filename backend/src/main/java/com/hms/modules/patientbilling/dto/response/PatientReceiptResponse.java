package com.hms.modules.patientbilling.dto.response;

import java.time.Instant;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.List;

public record PatientReceiptResponse(
        UUID id,
        UUID patientPaymentId,
        String receiptNumber,
        UUID documentId,
        Instant issuedAt,
        Instant createdAt,
        String hospitalName,
        String hospitalLogoUrl,
        String hospitalLegalName,
        String hospitalRegistrationNumber,
        String hospitalPhone,
        String hospitalEmail,
        String hospitalAddress,
        String branchName,
        String branchPhone,
        String branchAddress,
        UUID patientId,
        String patientName,
        String patientUhid,
        UUID appointmentId,
        String appointmentNumber,
        Instant appointmentDateTime,
        String departmentName,
        String doctorName,
        BigDecimal consultationFee,
        String currencyCode,
        BigDecimal amountReceived,
        String paymentMethod,
        String transactionReference,
        String collectedBy,
        BigDecimal remainingBalance,
        UUID collectionId,
        BigDecimal collectionTotal,
        List<PatientReceiptTenderResponse> tenders,
        String timeZone,
        UUID collectedByEmployeeId,
        String collectedByRole
) {
    public PatientReceiptResponse(
            UUID id,
            UUID patientPaymentId,
            String receiptNumber,
            UUID documentId,
            Instant issuedAt,
            Instant createdAt) {
        this(id, patientPaymentId, receiptNumber, documentId, issuedAt, createdAt,
                null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, List.of(), null, null, null);
    }
}