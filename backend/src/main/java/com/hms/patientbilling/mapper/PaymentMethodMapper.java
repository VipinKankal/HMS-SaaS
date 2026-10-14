package com.hms.patientbilling.mapper;

import com.hms.patientbilling.dto.request.PaymentMethodRequest;
import com.hms.patientbilling.dto.response.PaymentMethodResponse;
import com.hms.patientbilling.entity.PaymentMethod;
public final class PaymentMethodMapper {

    private PaymentMethodMapper() { }

    public static PaymentMethodResponse toResponse(PaymentMethod entity) {
        return new PaymentMethodResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(PaymentMethod entity, PaymentMethodRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setStatus(request.status());
    }
}