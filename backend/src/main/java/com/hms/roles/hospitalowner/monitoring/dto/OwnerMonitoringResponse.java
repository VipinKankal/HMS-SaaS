package com.hms.roles.hospitalowner.monitoring.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Owner view-only operational monitoring (FLOW-05 OPD & IPD monitoring).
 * Aggregates only - no clinical workflow actions are exposed.
 */
public record OwnerMonitoringResponse(
        UUID organizationId,
        UUID branchId,
        Instant asOf,
        OpdSummary opd,
        IpdSummary ipd
) {

    public record OpdSummary(
            long registered,
            long waiting,
            long inConsultation,
            long completedToday,
            long cancelledToday,
            long openQueue,
            List<VisitRow> recentVisits
    ) { }

    public record VisitRow(
            UUID visitId,
            String visitNumber,
            String patientUhid,
            String patientName,
            String doctorName,
            String status,
            Instant createdAt,
            Instant completedAt
    ) { }

    public record IpdSummary(
            long activeAdmissions,
            long admittedToday,
            long dischargedToday,
            long totalBeds,
            long occupiedBeds,
            long availableBeds,
            long occupancyPercent,
            List<AdmissionRow> recentAdmissions
    ) { }

    public record AdmissionRow(
            UUID admissionId,
            String admissionNumber,
            String patientUhid,
            String patientName,
            String doctorName,
            String status,
            Instant admittedAt,
            Instant dischargeAt
    ) { }
}
