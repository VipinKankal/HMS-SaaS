package com.hms.modules.invitation.dto.response;

import java.util.UUID;

/** Result of a successful invitation acceptance; the recipient proceeds to sign in. */
public record InvitationAcceptResponse(
        UUID userId,
        UUID organizationId,
        UUID branchId,
        String email,
        String roleCode
) { }
