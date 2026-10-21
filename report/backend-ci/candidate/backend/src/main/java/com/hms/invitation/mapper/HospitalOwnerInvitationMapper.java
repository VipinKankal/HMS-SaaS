package com.hms.invitation.mapper;

import com.hms.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.invitation.entity.HospitalOwnerInvitation;

public final class HospitalOwnerInvitationMapper {

    private HospitalOwnerInvitationMapper() { }

    public static HospitalOwnerInvitationResponse toResponse(HospitalOwnerInvitation entity, String inviteUrl) {
        return new HospitalOwnerInvitationResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getEmail(),
                entity.getRoleCode(),
                entity.getStatus(),
                entity.getExpiresAt(),
                entity.getCreatedAt(),
                entity.getAcceptedAt(),
                entity.getRevokedAt(),
                inviteUrl);
    }
}
