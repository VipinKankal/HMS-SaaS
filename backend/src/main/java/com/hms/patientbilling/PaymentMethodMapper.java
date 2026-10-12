package com.hms.patientbilling;

final class PaymentMethodMapper {

    private PaymentMethodMapper() { }

    static PaymentMethodResponse toResponse(PaymentMethod entity) {
        return new PaymentMethodResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(PaymentMethod entity, PaymentMethodRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setStatus(request.status());
    }
}