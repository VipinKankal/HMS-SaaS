package com.hms.saasbilling.mapper;

import com.hms.saasbilling.dto.response.SaasPaymentResponse;
import com.hms.saasbilling.entity.SaasPayment;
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
