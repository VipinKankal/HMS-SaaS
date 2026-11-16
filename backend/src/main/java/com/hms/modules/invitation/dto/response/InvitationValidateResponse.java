package com.hms.modules.invitation.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Public preview of a pending invitation, returned by the token-validation endpoint so the
 * acceptance screen can display the hospital/organization and the intended account before
 * the recipient sets a password. Never exposes the token or its hash.
 */
public record InvitationValidateResponse(
        UUID organizationId,
        String organizationName,
        String ownerName,
        UUID branchId,
        String branchName,
        String email,
        String roleCode,
        String status,
        Instant expiresAt,
        boolean valid,
        String hospitalLoginUrl
) { }
