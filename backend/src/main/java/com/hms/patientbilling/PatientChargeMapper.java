package com.hms.patientbilling;

final class PatientChargeMapper {

    private PatientChargeMapper() { }

    static PatientChargeResponse toResponse(PatientCharge entity) {
        return new PatientChargeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getServiceId(),
                entity.getOpdVisitId(),
                entity.getAdmissionId(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getGrossAmount(),
                entity.getChargeDate(),
                entity.getStatus(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}