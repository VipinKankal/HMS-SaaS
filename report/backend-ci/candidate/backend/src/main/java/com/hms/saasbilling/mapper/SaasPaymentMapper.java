package com.hms.modules.saasbilling.mapper;

import com.hms.modules.saasbilling.dto.response.SaasPaymentResponse;
import com.hms.modules.saasbilling.entity.SaasPayment;
public final class SaasPaymentMapper {

    private SaasPaymentMapper() { }

    public static SaasPaymentResponse toResponse(SaasPayment entity) {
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
