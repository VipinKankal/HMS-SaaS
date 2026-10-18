package com.hms.owner.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Organization profile data for the Hospital Owner (FLOW-03 Page 02).
 */
public record OwnerOrganizationResponse(
        UUID organizationId,
        String organizationName,
        String organizationCode,
        String organizationEmail,
        String status,
        String currencyCode,
        String timezone,
        String ownerName,
        String ownerEmail,
        long branchCount,
        long activeBranchCount,
        String subscriptionModel,
        String companyName,
        Instant createdAt
) { }
