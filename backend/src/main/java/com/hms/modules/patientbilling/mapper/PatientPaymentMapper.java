package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentCollection;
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

    public static PatientPaymentResponse toResponse(
            PatientPayment entity,
            PatientPaymentCollection collection,
            String collectedByName) {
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
                entity.getUpdatedAt(),
                collection == null ? null : collection.getCollectedBy(),
                collectedByName == null && collection != null ? collection.getCollectedByName() : collectedByName,
                collection == null ? null : collection.getCollectedByRole(),
                collection == null ? null : collection.getCollectedAt(),
                collection == null ? null : collection.getOrganizationId(),
                collection == null ? null : collection.getBranchId());
    }
}