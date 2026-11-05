package com.hms.roles.superadmin.addons.dto;
import java.math.BigDecimal; import java.time.Instant; import java.util.List; import java.util.UUID;
public record AddOnResponse(UUID id, UUID companyId, String name, String code, String category, String entitlement,
 BigDecimal price, String billing, String status, List<String> eligiblePlanCodes, Instant createdAt, Instant updatedAt,
 String planCategory, String description, BigDecimal setupFee, BigDecimal discountPercent, BigDecimal taxPercent,
 BigDecimal entitlementQuantity, String entitlementUnit, String pricingType, Integer customDurationMonths,
 BigDecimal discountAmount, BigDecimal gstAmount, BigDecimal totalPayable, BigDecimal monthlyEquivalent) { }
