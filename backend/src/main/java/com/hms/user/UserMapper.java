package com.hms.user;

import java.util.List;

final class UserMapper {

    private UserMapper() { }

    static UserResponse toResponse(User entity,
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
                entity.getUpdatedAt());
    }
}
