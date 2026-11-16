package com.hms.modules.branch.mapper;

import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.organization.entity.Organization;
public final class BranchMapper {

    private BranchMapper() { }

    public static BranchResponse toResponse(Branch entity) {
        return new BranchResponse(
                entity.getId(),
                entity.getOrganization() == null ? null : entity.getOrganization().getId(),
                entity.getName(),
                entity.getCode(),
                entity.getRegistrationNumber(),
                entity.getPhone(),
                entity.getEmail(),
                entity.getAddressLine1(),
                entity.getAddressLine2(),
                entity.getCity(),
                entity.getState(),
                entity.getCountry(),
                entity.getPostalCode(),
                entity.getTimezone(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.isMainBranch(),
                entity.getSetupStatus());
    }

    public static void apply(Branch entity, BranchRequest request, Organization organization) {
        entity.setOrganization(organization);
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setRegistrationNumber(request.registrationNumber());
        entity.setPhone(request.phone());
        entity.setEmail(request.email());
        entity.setAddressLine1(request.addressLine1());
        entity.setAddressLine2(request.addressLine2());
        entity.setCity(request.city());
        entity.setState(request.state());
        entity.setCountry(request.country());
        entity.setPostalCode(request.postalCode());
        entity.setTimezone(request.timezone());
        entity.setStatus(request.status());
        entity.setMainBranch(request.mainBranch() == null ? false : request.mainBranch());
    }
}
