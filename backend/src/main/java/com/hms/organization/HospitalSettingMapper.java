package com.hms.organization;

final class HospitalSettingMapper {

    private HospitalSettingMapper() { }

    static HospitalSettingResponse toResponse(HospitalSetting entity) {
        return new HospitalSettingResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getHospitalName(),
                entity.getLegalName(),
                entity.getLogoUrl(),
                entity.getDefaultLanguage(),
                entity.getTimezone(),
                entity.getCurrencyCode(),
                entity.getDateFormat(),
                entity.getTimeFormat(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(HospitalSetting entity, HospitalSettingRequest request) {
        entity.setHospitalName(request.hospitalName());
        entity.setLegalName(request.legalName());
        entity.setLogoUrl(request.logoUrl());
        entity.setDefaultLanguage(request.defaultLanguage());
        entity.setTimezone(request.timezone());
        entity.setCurrencyCode(request.currencyCode());
        entity.setDateFormat(request.dateFormat());
        entity.setTimeFormat(request.timeFormat());
    }
}
