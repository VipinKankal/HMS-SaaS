package com.hms.organization;

import com.hms.company.Company;

final class OrganizationMapper {

    private OrganizationMapper() { }

    static OrganizationResponse toResponse(Organization entity) {
        return new OrganizationResponse(
                entity.getId(),
                entity.getCompany() == null ? null : entity.getCompany().getId(),
                entity.getName(),
                entity.getLegalName(),
                entity.getCode(),
                entity.getRegistrationNumber(),
                entity.getEmail(),
                entity.getPhone(),
                entity.getAddressLine1(),
                entity.getAddressLine2(),
                entity.getCity(),
                entity.getState(),
                entity.getCountry(),
                entity.getPostalCode(),
                entity.getTimezone(),
                entity.getCurrencyCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Organization entity, OrganizationRequest request, Company company) {
        entity.setCompany(company);
        entity.setName(request.name());
        entity.setLegalName(request.legalName());
        entity.setCode(request.code());
        entity.setRegistrationNumber(request.registrationNumber());
        entity.setEmail(request.email());
        entity.setPhone(request.phone());
        entity.setAddressLine1(request.addressLine1());
        entity.setAddressLine2(request.addressLine2());
        entity.setCity(request.city());
        entity.setState(request.state());
        entity.setCountry(request.country());
        entity.setPostalCode(request.postalCode());
        entity.setTimezone(request.timezone());
        entity.setCurrencyCode(request.currencyCode());
        entity.setStatus(request.status());
    }
}
