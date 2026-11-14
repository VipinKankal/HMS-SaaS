package com.hms.modules.adminsetup.dto;

import java.util.UUID;

public record AdminSetupPasswordResponse(UUID userId, UUID organizationId,
                                         UUID branchId, String email, String status) {}
