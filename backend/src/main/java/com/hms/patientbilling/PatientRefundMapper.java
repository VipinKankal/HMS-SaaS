package com.hms.patientbilling;

final class PatientRefundMapper {

    private PatientRefundMapper() { }

    static PatientRefundResponse toResponse(PatientRefund entity) {
        return new PatientRefundResponse(
                entity.getId(),
                entity.getPatientPaymentId(),
                entity.getRefundMethodId(),
                entity.getAmount(),
                entity.getReason(),
                entity.getStatus(),
                entity.getRequestedBy(),
                entity.getApprovedBy(),
                entity.getProcessedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}