package com.hms.saasbilling.mapper;

import com.hms.saasbilling.dto.response.SaasInvoiceItemResponse;
import com.hms.saasbilling.dto.response.SaasInvoiceResponse;
import com.hms.saasbilling.dto.response.SaasTaxRecordResponse;
import com.hms.saasbilling.entity.SaasInvoice;
import com.hms.saasbilling.SaasDiscountResponse;
public final class SaasInvoiceMapper {

    private SaasInvoiceMapper() { }

    public static SaasInvoiceResponse toResponse(SaasInvoice entity,
                                          java.util.List<SaasInvoiceItemResponse> items,
                                          java.util.List<SaasDiscountResponse> discounts,
                                          java.util.List<SaasTaxRecordResponse> taxes) {
        return new SaasInvoiceResponse(
                entity.getId(),
                entity.getCompanyId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getSubscriptionId(),
                entity.getInvoiceNumber(),
                entity.getStatus(),
                entity.getSubtotal(),
                entity.getDiscountAmount(),
                entity.getTaxableAmount(),
                entity.getTaxAmount(),
                entity.getRoundOff(),
                entity.getGrandTotal(),
                entity.getPaidAmount(),
                entity.getOutstandingAmount(),
                entity.getIssuedAt(),
                entity.getDueAt(),
                items,
                discounts,
                taxes,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
