package com.hms.modules.onboarding.event;

import java.util.UUID;

/**
 * Published when a SaaS payment is verified as successful through the trusted
 * webhook infrastructure. Listeners use the invoiceId to determine whether the
 * payment is linked to a branch onboarding and activate it accordingly.
 */
public record PaymentVerifiedEvent(
        UUID paymentId,
        UUID invoiceId,
        UUID organizationId,
        String status
) { }
