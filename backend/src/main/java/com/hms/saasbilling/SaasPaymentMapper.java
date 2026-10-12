package com.hms.saasbilling;

final class SaasPaymentMapper {

    private SaasPaymentMapper() { }

    static SaasPaymentResponse toResponse(SaasPayment entity) {
        return new SaasPaymentResponse(
                entity.getId(),
                entity.getSaasInvoiceId(),
                entity.getOrganizationId(),
                entity.getAmount(),
                entity.getCurrencyCode(),
                entity.getStatus(),
                entity.getPaidAt(),
                entity.getReferenceNumber(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
