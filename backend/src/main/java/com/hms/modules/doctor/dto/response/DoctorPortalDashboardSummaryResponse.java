package com.hms.modules.doctor.dto.response;

public record DoctorPortalDashboardSummaryResponse(
        long assignedPatients,
        long appointments,
        long pendingConsults,
        long completedToday,
        String timeZone
) { }
