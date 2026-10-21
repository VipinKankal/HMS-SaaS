package com.hms.modules.receptionist.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Minimal administrative reprint payload; intentionally excludes clinical notes. */
public record AdmissionSlipResponse(UUID admissionId, String admissionNumber, UUID patientId,
        UUID organizationId, String organizationName, UUID branchId, String branchName,
        UUID bedId, UUID admittingDoctorId, Instant admittedAt, String status) { }
