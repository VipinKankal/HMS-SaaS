package com.hms.modules.staff.mapper;

import com.hms.modules.staff.dto.response.StaffInvitationResponse;
import com.hms.modules.staff.entity.StaffInvitation;

public final class StaffInvitationMapper {

    private StaffInvitationMapper() { }

    public static StaffInvitationResponse toResponse(StaffInvitation entity) {
        Integer resendCount = entity.getResendCount();
        return new StaffInvitationResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getUserId(),
                entity.getEmail(),
                entity.getRoleCode(),
                entity.getDepartmentId(),
                entity.getStatus(),
                resendCount == null ? 0 : resendCount.intValue(),
                entity.getExpiresAt(),
                entity.getLastSentAt(),
                entity.getAcceptedAt(),
                entity.getRevokedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
