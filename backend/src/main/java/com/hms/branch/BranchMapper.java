package com.hms.branch;

import com.hms.organization.Organization;

final class BranchMapper {

    private BranchMapper() { }

    static BranchResponse toResponse(Branch entity) {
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
                entity.getUpdatedAt());
    }

    static void apply(Branch entity, BranchRequest request, Organization organization) {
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
    }
}
