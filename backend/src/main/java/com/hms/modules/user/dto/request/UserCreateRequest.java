package com.hms.modules.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UserCreateRequest(
        UUID organizationId,
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 100) String employeeCode,
        @Size(max = 30) String status,
        @NotBlank @Size(min = 8, max = 200) String password,
        Boolean mustChangePassword,
        @Size(max = 100) String roleCode,
        UUID branchId
) {
    @Override public String toString() { return "UserCreateRequest[redacted]"; }
}
