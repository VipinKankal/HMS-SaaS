package com.hms.modules.pricing.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** Atomic owner bulk price update; all requested price versions succeed or none do. */
public record BulkPriceVersionCreateRequest(@NotEmpty List<@Valid ServicePriceVersionCreateRequest> updates) { }
