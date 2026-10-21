package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Invitation acceptance performed by the intended staff member only. */
public record StaffInvitationAcceptRequest(
        @NotBlank @Size(max = 512) String token,
        @NotBlank @Size(min = 8, max = 200) String password
) {
    @Override public String toString() { return "StaffInvitationAcceptRequest[redacted]"; }
}
