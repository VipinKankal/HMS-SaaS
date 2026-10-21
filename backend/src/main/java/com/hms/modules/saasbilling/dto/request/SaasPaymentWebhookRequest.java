package com.hms.modules.saasbilling.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * SaaS payment gateway callback payload.
 */
public record SaasPaymentWebhookRequest(
        @NotNull(message = "must not be null")
        UUID paymentId,

        @NotBlank(message = "must not be blank")
        @Size(max = 255, message = "must be at most 255 characters")
        String transactionReference,

        @NotBlank(message = "must not be blank")
        @Size(max = 40, message = "must be at most 40 characters")
        @jakarta.validation.constraints.Pattern(regexp = "SUCCESS|FAILED|PENDING")
        String status,

        @Size(max = 100, message = "must be at most 100 characters")
        String gatewayResponseCode,

        @Size(max = 255, message = "must be at most 255 characters")
        String gatewayRequestId
) { }