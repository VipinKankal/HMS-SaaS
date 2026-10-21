package com.hms.modules.onboarding.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Invitation status response for a branch onboarding. Displays the immutable saved
 * admin email and whether the invitation is currently locked or unlocked.
 */
public record BranchOnboardingInvitationStatusResponse(
        UUID onboardingId,
        UUID branchId,
        String adminEmail,
        boolean locked,
        String lockReason,
        UUID invitationId,
        String invitationStatus,
        Instant invitedAt,
        Instant expiresAt
) { }
