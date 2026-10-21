package com.hms.modules.onboarding.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Branch onboarding response. The {@code adminEmail} field reflects the immutable saved
 * email. It is always present (even before payment) for display, but the invitation
 * endpoint derives the recipient from this persisted value rather than any client input.
 * The {@code invitationLocked} flag tells the frontend whether the invitation can be sent.
 */
public record BranchOnboardingResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID planId,
        UUID subscriptionId,
        UUID invoiceId,
        UUID paymentId,
        String adminEmail,
        String status,
        String branchName,
        String planName,
        BigDecimal amountDue,
        String currencyCode,
        String paymentReference,
        UUID invitationId,
        boolean invitationLocked,
        boolean paymentRequired,
        Instant activatedAt,
        Instant invitedAt,
        Instant cancelledAt,
        UUID reviewedBy,
        Instant reviewedAt,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt,
        String hospitalName,
        String branchCode,
        String branchType,
        String branchPhone,
        String branchEmail,
        String addressLine1,
        String city,
        String state,
        String postalCode,
        String registrationNumber,
        String mapsLink,
        Integer expectedDoctors,
        Integer expectedStaff,
        Integer bedCapacity,
        String facilities,
        LocalDate expectedOpeningDate,
        String visitContactName,
        String visitContactMobile,
        LocalDate preferredVisitDate,
        LocalDate scheduledVisitDate,
        String visitStatus,
        Instant visitCompletedAt,
        String superAdminNotes
) { }
