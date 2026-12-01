package com.hms.modules.ipd.dto.response;

import java.util.UUID;

public record DoctorCandidateResponse(
        UUID doctorProfileId,
        String doctorName,
        String specialization) { }
