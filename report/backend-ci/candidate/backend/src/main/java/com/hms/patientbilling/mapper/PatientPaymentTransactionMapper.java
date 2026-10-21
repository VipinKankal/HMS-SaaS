package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.dto.response.PatientPaymentTransactionResponse;
import com.hms.modules.patientbilling.entity.PatientPaymentTransaction;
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