package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AdmissionDoctorRequest(
        @NotNull UUID doctorId,
        @Size(max = 100) String roleType,
        Boolean isPrimary
) { }
