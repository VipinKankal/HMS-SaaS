package com.hms.roles.hospitalowner.monitoring.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Owner view-only doctor monitoring (FLOW-06). Directory plus operational
 * counters; no doctor role management or clinical actions are exposed here.
 */
public record OwnerDoctorMonitoringResponse(
        UUID organizationId,
        UUID branchId,
        Instant asOf,
        List<DoctorRow> doctors
) {

    public record DoctorRow(
            UUID doctorId,
            UUID userId,
            String name,
            String email,
            String specialization,
            String qualification,
            String status,
            long appointmentsToday,
            long openQueueToday,
            long completedToday,
            long completedVisits30d,
            long activeAdmissions
    ) { }
}
