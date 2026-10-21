package com.hms.patientbilling.mapper;

import com.hms.patientbilling.dto.response.PatientPaymentTransactionResponse;
import com.hms.patientbilling.entity.PatientPaymentTransaction;
public final class PatientPaymentTransactionMapper {

    private PatientPaymentTransactionMapper() { }

    public static PatientPaymentTransactionResponse toResponse(PatientPaymentTransaction entity) {
        return new PatientPaymentTransactionResponse(
                entity.getId(),
                entity.getPatientPaymentId(),
                entity.getGatewayName(),
                entity.getTransactionReference(),
                entity.getGatewayRequestId(),
                entity.getGatewayResponseCode(),
                entity.getAmount(),
                entity.getStatus(),
                entity.getInitiatedAt(),
                entity.getCompletedAt(),
                entity.getFailureReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}