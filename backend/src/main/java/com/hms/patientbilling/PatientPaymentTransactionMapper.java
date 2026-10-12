package com.hms.patientbilling;

final class PatientPaymentTransactionMapper {

    private PatientPaymentTransactionMapper() { }

    static PatientPaymentTransactionResponse toResponse(PatientPaymentTransaction entity) {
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