package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PendingDischargeClearanceResponse(
        UUID admissionId,
        String admissionNumber,
        UUID patientId,
        Instant admittedAt,
        Instant effectiveDischargeAt,
        String clearanceType,
        Instant requestedAt,
        String patientName,
        String patientUhid,
        String branchName,
        String treatingDoctorName,
        String diagnosisSummary,
        String treatmentSummary
) {
    public PendingDischargeClearanceResponse(
            UUID admissionId, String admissionNumber, UUID patientId, Instant admittedAt,
            Instant effectiveDischargeAt, String clearanceType, Instant requestedAt) {
        this(admissionId, admissionNumber, patientId, admittedAt, effectiveDischargeAt,
                clearanceType, requestedAt, null, null, null, null, null, null);
    }
}
