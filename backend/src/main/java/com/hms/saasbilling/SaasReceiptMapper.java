package com.hms.saasbilling;

final class SaasReceiptMapper {

    private SaasReceiptMapper() { }

    static SaasReceiptResponse toResponse(SaasReceipt entity) {
        return new SaasReceiptResponse(
                entity.getId(),
                entity.getSaasPaymentId(),
                entity.getReceiptNumber(),
                entity.getDocumentId(),
                entity.getIssuedAt(),
                entity.getCreatedAt());
    }
}
