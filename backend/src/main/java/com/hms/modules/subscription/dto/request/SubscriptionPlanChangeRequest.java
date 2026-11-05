package com.hms.modules.subscription.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SubscriptionPlanChangeRequest(@NotNull UUID planId) { }
