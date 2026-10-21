package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.entity.PatientReceipt;
public final class PatientReceiptMapper {

    private PatientReceiptMapper() { }

    public static PatientReceiptResponse toResponse(PatientReceipt entity) {
        return new PatientReceiptResponse(
                entity.getId(),
                entity.getPatientPaymentId(),
                entity.getReceiptNumber(),
                entity.getDocumentId(),
                entity.getIssuedAt(),
                entity.getCreatedAt());
    }
}