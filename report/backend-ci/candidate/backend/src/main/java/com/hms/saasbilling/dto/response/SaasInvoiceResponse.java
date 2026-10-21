package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.saasbilling.SaasDiscountResponse;
public record SaasInvoiceResponse(
        UUID id,
        UUID companyId,
        UUID organizationId,
        UUID branchId,
        UUID subscriptionId,
        String invoiceNumber,
        String status,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxableAmount,
        BigDecimal taxAmount,
        BigDecimal roundOff,
        BigDecimal grandTotal,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        Instant issuedAt,
        Instant dueAt,
        List<SaasInvoiceItemResponse> items,
        List<SaasDiscountResponse> discounts,
        List<SaasTaxRecordResponse> taxes,
        Instant createdAt,
        Instant updatedAt
) { }
