package com.hms.modules.saasbilling.mapper;

import com.hms.modules.saasbilling.dto.response.SaasReceiptResponse;
import com.hms.modules.saasbilling.entity.SaasReceipt;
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
