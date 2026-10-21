package com.hms.modules.saasbilling.mapper;

import com.hms.modules.saasbilling.dto.response.SaasInvoiceItemResponse;
import com.hms.modules.saasbilling.entity.SaasInvoiceItem;
public final class SaasInvoiceItemMapper {

    private SaasInvoiceItemMapper() { }

    public static SaasInvoiceItemResponse toResponse(SaasInvoiceItem entity) {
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
