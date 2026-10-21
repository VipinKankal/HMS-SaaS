package com.hms.modules.onboarding.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Payment initiation response returned after the owner initiates subscription payment
 * for a branch onboarding. The actual payment verification occurs server-side through
 * the trusted payment webhook infrastructure.
 */
public record BranchOnboardingPaymentResponse(
        UUID onboardingId,
        UUID invoiceId,
        UUID paymentId,
        String invoiceNumber,
        BigDecimal amount,
        String currencyCode,
        String status,
        String paymentReference
) { }
