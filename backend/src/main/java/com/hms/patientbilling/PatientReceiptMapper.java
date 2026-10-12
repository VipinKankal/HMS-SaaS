package com.hms.patientbilling;

final class PatientReceiptMapper {

    private PatientReceiptMapper() { }

    static PatientReceiptResponse toResponse(PatientReceipt entity) {
        return new PatientReceiptResponse(
                entity.getId(),
                entity.getPatientPaymentId(),
                entity.getReceiptNumber(),
                entity.getDocumentId(),
                entity.getIssuedAt(),
                entity.getCreatedAt());
    }
}