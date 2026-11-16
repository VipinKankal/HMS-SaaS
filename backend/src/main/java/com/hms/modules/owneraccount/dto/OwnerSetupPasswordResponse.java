package com.hms.modules.owneraccount.dto;

import java.util.UUID;

public record OwnerSetupPasswordResponse(UUID userId, UUID organizationId,
                                         String email, String status) {}
