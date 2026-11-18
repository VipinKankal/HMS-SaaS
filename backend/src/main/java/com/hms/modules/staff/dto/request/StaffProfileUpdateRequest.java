package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Safe employee-profile update. Employment-relevant fields only; login identity changes separate. */
public record StaffProfileUpdateRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 100) String employeeCode,
        UUID departmentId,
        @Size(max = 30) String employmentStatus,
        @Size(max = 500) String reason
) {
    @Override public String toString() { return "StaffProfileUpdateRequest[redacted]"; }
}
