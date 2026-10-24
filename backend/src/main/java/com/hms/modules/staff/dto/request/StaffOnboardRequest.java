package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Smart staff onboarding input captured by a hospital administrator. */
public record StaffOnboardRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 100) String employeeCode,
        @NotBlank @Size(max = 100) String roleCode,
        UUID branchId,
        UUID departmentId,
        @Size(max = 100) String doctorLevel,
        UUID shiftDefinitionId,
        @jakarta.validation.Valid StaffProfessionalDetailsRequest professionalDetails,
        Boolean sendInvitation,
        UUID requestKey
) {
    @Override public String toString() { return "StaffOnboardRequest[redacted]"; }
}
