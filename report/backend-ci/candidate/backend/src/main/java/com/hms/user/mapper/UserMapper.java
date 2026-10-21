package com.hms.modules.user.mapper;

import java.util.List;

import com.hms.modules.user.dto.response.UserBranchSummary;
import com.hms.modules.user.dto.response.UserResponse;
import com.hms.modules.user.dto.response.UserRoleSummary;
import com.hms.modules.user.entity.User;
public final class UserMapper {

    private UserMapper() { }

    public static UserResponse toResponse(User entity,
                                   List<UserRoleSummary> roles,
                                   List<UserBranchSummary> branches) {
        return new UserResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getEmployeeCode(),
                entity.getFirstName(),
                entity.getMiddleName(),
                entity.getLastName(),
                entity.getEmail(),
                entity.getPhone(),
                entity.getStatus(),
                roles == null ? List.of() : roles,
                branches == null ? List.of() : branches,
                entity.getLastLoginAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getAccountStatus());
    }
}
