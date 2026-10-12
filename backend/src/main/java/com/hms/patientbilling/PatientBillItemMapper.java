package com.hms.patientbilling;

final class PatientBillItemMapper {

    private PatientBillItemMapper() { }

    static PatientBillItemResponse toResponse(PatientBillItem entity) {
        return new PatientBillItemResponse(
                entity.getId(),
                entity.getPatientBillId(),
                entity.getPatientChargeId(),
                entity.getServiceNameSnapshot(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getGrossAmount(),
                entity.getDiscountAmount(),
                entity.getTaxableAmount(),
                entity.getTaxAmount(),
                entity.getTotalAmount(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}