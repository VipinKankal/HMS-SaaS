package com.hms.patientbilling.mapper;

import com.hms.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.patientbilling.entity.PatientPayment;
public final class PatientPaymentMapper {

    private PatientPaymentMapper() { }

    public static PatientPaymentResponse toResponse(PatientPayment entity) {
        return new PatientPaymentResponse(
                entity.getId(),
                entity.getPatientBillId(),
                entity.getPatientId(),
                entity.getPaymentMethodId(),
                entity.getAmount(),
                entity.getCurrencyCode(),
                entity.getStatus(),
                entity.getPaidAt(),
                entity.getReferenceNumber(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}