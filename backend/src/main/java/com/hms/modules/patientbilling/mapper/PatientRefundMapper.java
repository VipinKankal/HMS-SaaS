package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.entity.PatientRefund;
public final class PatientRefundMapper {

    private PatientRefundMapper() { }

    public static PatientRefundResponse toResponse(PatientRefund entity) {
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
                entity.getUpdatedAt(),
                entity.getExecutionMethod(),
                entity.getExecutedAmount(),
                entity.getExecutionReference(),
                entity.getExecutionNotes(),
                entity.getProcessedBy(),
                entity.getProcessedByName(),
                entity.getProcessedByRole());
    }
}