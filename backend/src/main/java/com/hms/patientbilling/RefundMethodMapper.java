package com.hms.patientbilling;

final class RefundMethodMapper {

    private RefundMethodMapper() { }

    static RefundMethodResponse toResponse(RefundMethod entity) {
        return new RefundMethodResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(RefundMethod entity, RefundMethodRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setStatus(request.status());
    }
}