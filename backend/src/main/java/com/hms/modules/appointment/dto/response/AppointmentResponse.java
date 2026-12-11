package com.hms.modules.appointment.dto.response;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID doctorId,
        UUID departmentId,
        UUID appointmentTypeId,
        String appointmentNumber,
        Instant scheduledStartAt,
        Instant scheduledEndAt,
        String status,
        String notes,
        UUID bookedBy,
        Instant createdAt,
        Instant updatedAt,
        String patientName,
        String patientMrn,
        Integer patientAge,
        String patientGender,
        String doctorDisplayName,
        String departmentName,
        String appointmentTypeName,
        BigDecimal bookingFee,
        String paymentStatus,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        String billNumber,
        String receiptNumber,
        String opdToken,
<<<<<<< Updated upstream
        String queueStatus,
        UUID consultationFeeVersionId,
        String consultationType,
        BigDecimal consultationFee,
        String currency,
        Integer followUpValidityDaysSnapshot,
        java.time.LocalDate followUpEligibleUntil,
        boolean readOnlyFee,
        Instant bookedAt,
        String consultationMode,
        String reason,
        UUID patientBillId,
        BigDecimal totalAmount
=======
        String queueStatus
>>>>>>> Stashed changes
) {
}
