package com.hms.modules.subscription.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SubscriptionAddOnRequest(@NotNull UUID addOnId) { }
