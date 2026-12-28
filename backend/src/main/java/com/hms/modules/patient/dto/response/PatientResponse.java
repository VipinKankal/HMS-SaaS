package com.hms.modules.patient.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PatientResponse(
        UUID id,
        UUID organizationId,
        String uhid,
        String firstName,
        String middleName,
        String lastName,
        LocalDate dateOfBirth,
        UUID genderId,
        UUID bloodGroupId,
        String maritalStatus,
        String occupation,
        String status,
        Instant deceasedAt,
        Instant createdAt,
        Instant updatedAt,
        String registrationMode,
        String mobileNumber,
        Instant lastVisitAt
) {
    public PatientResponse(UUID id, UUID organizationId, String uhid, String firstName, String middleName,
            String lastName, LocalDate dateOfBirth, UUID genderId, UUID bloodGroupId, String maritalStatus,
            String occupation, String status, Instant deceasedAt, Instant createdAt, Instant updatedAt,
            String registrationMode, String mobileNumber) {
        this(id, organizationId, uhid, firstName, middleName, lastName, dateOfBirth, genderId, bloodGroupId,
                maritalStatus, occupation, status, deceasedAt, createdAt, updatedAt, registrationMode,
                mobileNumber, null);
    }
}
