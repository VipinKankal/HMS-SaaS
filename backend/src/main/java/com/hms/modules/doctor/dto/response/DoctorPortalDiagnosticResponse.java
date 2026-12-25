package com.hms.modules.doctor.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DoctorPortalDiagnosticResponse(
        String id,
        UUID patientId,
        String patientName,
        String patientMrn,
        Integer patientAge,
        String patientGender,
        String latestTest,
        String department,
        String latestResult,
        String status,
        Instant latestReportDate,
        long recordCount,
        long reportCount,
        UUID reportId,
        UUID orderId,
        UUID orderingDoctorId,
        String orderingDoctorName,
        boolean crossDoctor
) {
}
