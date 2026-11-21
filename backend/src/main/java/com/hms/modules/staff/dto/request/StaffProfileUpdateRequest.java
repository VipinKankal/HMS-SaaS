package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Editable staff profile fields; role and generated staff ID are intentionally immutable. */
public record StaffProfileUpdateRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 100) String employeeCode,
        UUID departmentId,
        @Size(max = 30) String employmentStatus,
        @Size(max = 500) String reason,
        @jakarta.validation.Valid StaffProfessionalDetailsRequest professionalDetails
) {
    public StaffProfileUpdateRequest(String firstName, String middleName, String lastName, String email,
            String phone, String employeeCode, UUID departmentId, String employmentStatus, String reason) {
        this(firstName, middleName, lastName, email, phone, employeeCode, departmentId, employmentStatus,
                reason, null);
    }

    @Override public String toString() { return "StaffProfileUpdateRequest[redacted]"; }
}
