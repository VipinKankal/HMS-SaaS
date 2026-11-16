package com.hms.roles.superadmin.hospitals.dto;

import java.time.Instant;
import java.util.UUID;

public record HospitalRegistrationResponse(
        UUID id, String hospitalName, String hospitalCode, String registrationStatus,
        String setupStatus, Instant createdAt, String hospitalUrl
) { }
