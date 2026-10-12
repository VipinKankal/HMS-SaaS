package com.hms.branch;

final class BranchSettingMapper {

    private BranchSettingMapper() { }

    static BranchSettingResponse toResponse(BranchSetting entity) {
        return new BranchSettingResponse(
                entity.getId(),
                entity.getBranchId(),
                entity.getDisplayName(),
                entity.getLogoUrl(),
                entity.getTimezone(),
                entity.getReceiptPrefix(),
                entity.getInvoicePrefix(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(BranchSetting entity, BranchSettingRequest request) {
        entity.setDisplayName(request.displayName());
        entity.setLogoUrl(request.logoUrl());
        entity.setTimezone(request.timezone());
        entity.setReceiptPrefix(request.receiptPrefix());
        entity.setInvoicePrefix(request.invoicePrefix());
    }
}
