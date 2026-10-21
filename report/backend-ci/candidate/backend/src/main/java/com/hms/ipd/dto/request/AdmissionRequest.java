package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AdmissionRequest(
        @NotNull UUID patientId,
        UUID admissionTypeId,
        UUID admittingDoctorId,
        UUID bedId,
        String reason
) { }
