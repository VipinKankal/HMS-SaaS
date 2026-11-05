package com.hms.roles.superadmin.addons.dto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
public record AddOnRequest(@NotNull UUID companyId, @NotBlank @Size(max=100) String name,
 @Size(max=50) String code, @NotBlank @Size(max=30) String category,
 @NotBlank @Size(max=255) String entitlement, @NotNull @DecimalMin("0.0") BigDecimal price,
 @NotBlank @Size(max=30) String billing, @Pattern(regexp="DRAFT|ACTIVE|INACTIVE") String status,
 @Size(max=50) List<@NotBlank @Size(max=50) String> eligiblePlanCodes,
 @Size(max=30) String planCategory, @Size(max=4000) String description,
 @DecimalMin("0.0") BigDecimal setupFee, @DecimalMin("0.0") BigDecimal discountPercent,
 @DecimalMin("0.0") BigDecimal taxPercent, @DecimalMin("0.0") BigDecimal entitlementQuantity,
 @Size(max=30) String entitlementUnit, @Size(max=30) String pricingType, @jakarta.validation.constraints.Min(1) Integer customDurationMonths) { }
