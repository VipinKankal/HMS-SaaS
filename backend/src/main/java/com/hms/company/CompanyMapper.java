package com.hms.company;

final class CompanyMapper {

    private CompanyMapper() { }

    static CompanyResponse toResponse(Company entity) {
        return new CompanyResponse(
                entity.getId(),
                entity.getName(),
                entity.getLegalName(),
                entity.getCode(),
                entity.getEmail(),
                entity.getPhone(),
                entity.getWebsite(),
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

    static void apply(Company entity, CompanyRequest request) {
        entity.setName(request.name());
        entity.setLegalName(request.legalName());
        entity.setCode(request.code());
        entity.setEmail(request.email());
        entity.setPhone(request.phone());
        entity.setWebsite(request.website());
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
