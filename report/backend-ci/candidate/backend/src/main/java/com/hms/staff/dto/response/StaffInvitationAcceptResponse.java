package com.hms.modules.staff.dto.response;

import java.util.UUID;

/** Result of an accepted staff invitation. */
public record StaffInvitationAcceptResponse(
        UUID staffId,
        UUID organizationId,
        UUID branchId,
        String email,
        String roleCode,
        String accountStatus
) { }
