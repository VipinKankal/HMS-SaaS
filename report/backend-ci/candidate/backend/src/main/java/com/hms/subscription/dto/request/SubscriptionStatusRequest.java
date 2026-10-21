package com.hms.subscription.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubscriptionStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }