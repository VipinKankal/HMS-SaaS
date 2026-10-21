package com.hms.modules.branch.mapper;

import com.hms.modules.branch.dto.request.BranchSettingRequest;
import com.hms.modules.branch.dto.response.BranchSettingResponse;
import com.hms.modules.branch.entity.BranchSetting;
public final class BranchSettingMapper {

    private BranchSettingMapper() { }

    public static BranchSettingResponse toResponse(BranchSetting entity) {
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

    public static void apply(BranchSetting entity, BranchSettingRequest request) {
        entity.setDisplayName(request.displayName());
        entity.setLogoUrl(request.logoUrl());
        entity.setTimezone(request.timezone());
        entity.setReceiptPrefix(request.receiptPrefix());
        entity.setInvoicePrefix(request.invoicePrefix());
    }
}
