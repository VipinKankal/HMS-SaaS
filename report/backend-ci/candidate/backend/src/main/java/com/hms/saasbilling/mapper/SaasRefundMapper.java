package com.hms.saasbilling.mapper;

import com.hms.saasbilling.dto.response.SaasRefundResponse;
import com.hms.saasbilling.entity.SaasRefund;
public final class SaasRefundMapper {

    private SaasRefundMapper() { }

    public static SaasRefundResponse toResponse(SaasRefund entity) {
        return new SaasRefundResponse(
                entity.getId(),
                entity.getSaasPaymentId(),
                entity.getAmount(),
                entity.getReason(),
                entity.getStatus(),
                entity.getRequestedBy(),
                entity.getApprovedBy(),
                entity.getProcessedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
