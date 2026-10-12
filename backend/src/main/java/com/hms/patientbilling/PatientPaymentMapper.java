package com.hms.patientbilling;

final class PatientPaymentMapper {

    private PatientPaymentMapper() { }

    static PatientPaymentResponse toResponse(PatientPayment entity) {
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