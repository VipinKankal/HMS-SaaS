package com.hms.modules.organization.mapper;

import com.hms.modules.organization.dto.request.HospitalSettingRequest;
import com.hms.modules.organization.dto.response.HospitalSettingResponse;
import com.hms.modules.organization.entity.HospitalSetting;

public final class HospitalSettingMapper {

    private HospitalSettingMapper() {
    }

    public static HospitalSettingResponse toResponse(HospitalSetting entity) {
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
                entity.getIpdPartialGraceMinutes() == null ? 120 : entity.getIpdPartialGraceMinutes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(HospitalSetting entity, HospitalSettingRequest request) {
        applyText(entity::getHospitalName, entity::setHospitalName, request.hospitalName());
        applyText(entity::getLegalName, entity::setLegalName, request.legalName());
        applyText(entity::getLogoUrl, entity::setLogoUrl, request.logoUrl());
        applyText(entity::getDefaultLanguage, entity::setDefaultLanguage, request.defaultLanguage());
        applyText(entity::getTimezone, entity::setTimezone, request.timezone());
        applyText(entity::getCurrencyCode, entity::setCurrencyCode, request.currencyCode());
        applyText(entity::getDateFormat, entity::setDateFormat, request.dateFormat());
        applyText(entity::getTimeFormat, entity::setTimeFormat, request.timeFormat());
        entity.setIpdPartialGraceMinutes(request.ipdPartialGraceMinutes() == null
                ? 120
                : request.ipdPartialGraceMinutes());
    }

    private static void applyText(java.util.function.Supplier<String> getter,
            java.util.function.Consumer<String> setter,
            String requested) {
        if (requested != null && !requested.isBlank()) {
            setter.accept(requested.trim());
        } else if (getter.get() == null) {
            setter.accept("");
        }
    }
}

            
            