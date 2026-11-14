package com.hms.modules.organization.mapper;

import com.hms.modules.organization.dto.request.OrganizationRequest;
import com.hms.modules.organization.dto.response.OrganizationResponse;
import com.hms.modules.organization.entity.Organization;
public final class OrganizationMapper {

    private OrganizationMapper() { }

    public static OrganizationResponse toResponse(Organization entity) {
        return toResponse(entity, null);
    }

    public static OrganizationResponse toResponse(Organization entity, String hospitalUrl) {
        return new OrganizationResponse(
                entity.getId(),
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
                entity.getUpdatedAt(),
                entity.getSlug(),
                entity.getHospitalType(),
                entity.getEstablishedYear(),
                entity.getGstin(),
                entity.getWebsite(),
                entity.getOwnerName(),
                entity.getOwnerEmail(),
                entity.getOwnerMobile(),
                entity.getRegistrationNotes(), hospitalUrl,
                entity.getRegistrationStatus(), entity.getHospitalSetupStatus());
    }

    public static void apply(Organization entity, OrganizationRequest request) {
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
        if (request.hospitalType() != null) entity.setHospitalType(request.hospitalType());
        if (request.establishedYear() != null) entity.setEstablishedYear(request.establishedYear());
        if (request.gstin() != null) entity.setGstin(request.gstin());
        if (request.website() != null) entity.setWebsite(request.website());
        if (request.ownerName() != null) entity.setOwnerName(request.ownerName());
        if (request.ownerMobile() != null) entity.setOwnerMobile(request.ownerMobile());
        if (request.registrationNotes() != null) entity.setRegistrationNotes(request.registrationNotes());
    }
}
