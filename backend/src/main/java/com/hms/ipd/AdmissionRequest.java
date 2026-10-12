package com.hms.ipd;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AdmissionRequest(
        @NotNull UUID patientId,
        UUID admissionTypeId,
        UUID admittingDoctorId,
        UUID bedId,
        String reason
) { }
