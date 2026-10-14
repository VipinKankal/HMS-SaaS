package com.hms.saasbilling.mapper;

import com.hms.saasbilling.dto.response.SaasReceiptResponse;
import com.hms.saasbilling.entity.SaasReceipt;
public final class SaasReceiptMapper {

    private SaasReceiptMapper() { }

    public static SaasReceiptResponse toResponse(SaasReceipt entity) {
        return new SaasReceiptResponse(
                entity.getId(),
                entity.getSaasPaymentId(),
                entity.getReceiptNumber(),
                entity.getDocumentId(),
                entity.getIssuedAt(),
                entity.getCreatedAt());
    }
}
