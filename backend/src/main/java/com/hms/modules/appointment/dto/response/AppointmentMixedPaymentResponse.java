package com.hms.modules.appointment.dto.response;

import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AppointmentMixedPaymentResponse(
        UUID collectionId,
        BigDecimal collectedAmount,
        List<PatientPaymentResponse> payments) {
}
