package com.hms.saasbilling;

final class SaasInvoiceItemMapper {

    private SaasInvoiceItemMapper() { }

    static SaasInvoiceItemResponse toResponse(SaasInvoiceItem entity) {
        return new SaasInvoiceItemResponse(
                entity.getId(),
                entity.getSaasInvoiceId(),
                entity.getPlanId(),
                entity.getDescription(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getPriceSnapshot(),
                entity.getAmount(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
