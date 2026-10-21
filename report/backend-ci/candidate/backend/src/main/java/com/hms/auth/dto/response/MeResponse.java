package com.hms.modules.auth.dto.response;

import java.util.UUID;

public record MeResponse(
        UUID id,
        String email,
        String firstName,
        String middleName,
        String lastName,
        String phone,
        String employeeCode,
        String status,
        UUID organizationId,
        UUID branchId,
        java.util.List<String> roles,
        java.util.List<String> permissions,
        java.util.List<String> features
) {
}
