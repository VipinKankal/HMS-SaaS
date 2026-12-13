package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PatientPaymentCollectionReceiptResponse(
        UUID collectionId,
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
        BigDecimal collectionTotal,
        Instant collectionDateTime,
        BigDecimal remainingBalance,
        String collectedBy,
        List<PatientReceiptTenderResponse> tenders,
        String timeZone) {
}
