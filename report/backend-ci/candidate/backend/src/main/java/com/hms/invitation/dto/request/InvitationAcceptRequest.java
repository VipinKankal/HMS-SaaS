package com.hms.modules.invitation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Public payload submitted by the invitation recipient to activate their account. The email
 * must match the address the invitation was issued to; the password is validated against the
 * central password policy during account creation.
 */
public record InvitationAcceptRequest(
        @NotBlank String token,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @Size(max = 30) String phone,
        @NotBlank @Size(min = 8, max = 200) String password
) {
    @Override public String toString() { return "InvitationAcceptRequest[redacted]"; }
}
