package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.dto.request.RefundMethodRequest;
import com.hms.modules.patientbilling.dto.response.RefundMethodResponse;
import com.hms.modules.patientbilling.entity.RefundMethod;
public final class RefundMethodMapper {

    private RefundMethodMapper() { }

    public static RefundMethodResponse toResponse(RefundMethod entity) {
        return new RefundMethodResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(RefundMethod entity, RefundMethodRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setStatus(request.status());
    }
}