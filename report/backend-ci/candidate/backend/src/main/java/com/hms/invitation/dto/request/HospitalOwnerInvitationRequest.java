package com.hms.modules.invitation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record HospitalOwnerInvitationRequest(
        @NotNull UUID organizationId,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 100) String roleCode,
        UUID branchId
) { }
