package com.hms.staff.mapper;

import com.hms.staff.dto.response.StaffInvitationResponse;
import com.hms.staff.entity.StaffInvitation;

public final class StaffInvitationMapper {

    private StaffInvitationMapper() { }

    public static StaffInvitationResponse toResponse(StaffInvitation entity) {
        return new StaffInvitationResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getUserId(),
                entity.getEmail(),
                entity.getRoleCode(),
                entity.getDepartmentId(),
                entity.getStatus(),
                entity.getResendCount() == null ? 0 : entity.getResendCount(),
                entity.getExpiresAt(),
                entity.getLastSentAt(),
                entity.getAcceptedAt(),
                entity.getRevokedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
