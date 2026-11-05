package com.hms.roles.superadmin.addons.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.util.List;
import com.hms.common.persistence.ApplicationAssignedUuidAuditEntity;
import com.hms.roles.superadmin.company.entity.Company;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
@Table(name = "add_on_plans", uniqueConstraints = @UniqueConstraint(name = "uq_add_on_plans_company_code", columnNames = {"company_id", "code"}))
public class AddOn extends ApplicationAssignedUuidAuditEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;
    @Column(nullable = false, length = 100) private String name;
    @Column(nullable = false, length = 50) private String code;
    @Column(nullable = false, length = 30) private String category;
    @Column(nullable = false, length = 255) private String entitlement;
    @Column(nullable = false, precision = 19, scale = 4) private BigDecimal price;
    @Column(nullable = false, length = 30) private String billing;
    @Column(name = "custom_duration_months") private Integer customDurationMonths;
    @Column(name = "pricing_type", nullable = false, length = 30) private String pricingType;
    @Column(name = "plan_category", nullable = false, length = 30) private String planCategory;
    @Column(length = 4000) private String description;
    @Column(name = "setup_fee", precision = 19, scale = 4) private BigDecimal setupFee;
    @Column(name = "discount_percent", precision = 5, scale = 2) private BigDecimal discountPercent;
    @Column(name = "tax_percent", precision = 5, scale = 2) private BigDecimal taxPercent;
    @Column(name = "entitlement_quantity") private BigDecimal entitlementQuantity;
    @Column(name = "entitlement_unit", length = 30) private String entitlementUnit;
    @Column(nullable = false, length = 30) private String status;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "eligible_plan_codes", columnDefinition = "jsonb", nullable = false)
    private List<String> eligiblePlanCodes;
    public Company getCompany() { return company; } public void setCompany(Company value) { company = value; }
    public String getName() { return name; } public void setName(String value) { name = value; }
    public String getCode() { return code; } public void setCode(String value) { code = value; }
    public String getCategory() { return category; } public void setCategory(String value) { category = value; }
    public String getEntitlement() { return entitlement; } public void setEntitlement(String value) { entitlement = value; }
    public BigDecimal getPrice() { return price; } public void setPrice(BigDecimal value) { price = value; }
    public String getBilling() { return billing; } public void setBilling(String value) { billing = value; }
    public Integer getCustomDurationMonths() { return customDurationMonths; } public void setCustomDurationMonths(Integer value) { customDurationMonths = value; }
    public String getPricingType() { return pricingType; } public void setPricingType(String value) { pricingType = value; }
    public String getPlanCategory() { return planCategory; } public void setPlanCategory(String value) { planCategory = value; }
    public String getDescription() { return description; } public void setDescription(String value) { description = value; }
    public BigDecimal getSetupFee() { return setupFee; } public void setSetupFee(BigDecimal value) { setupFee = value; }
    public BigDecimal getDiscountPercent() { return discountPercent; } public void setDiscountPercent(BigDecimal value) { discountPercent = value; }
    public BigDecimal getTaxPercent() { return taxPercent; } public void setTaxPercent(BigDecimal value) { taxPercent = value; }
    public BigDecimal getEntitlementQuantity() { return entitlementQuantity; } public void setEntitlementQuantity(BigDecimal value) { entitlementQuantity = value; }
    public String getEntitlementUnit() { return entitlementUnit; } public void setEntitlementUnit(String value) { entitlementUnit = value; }
    public String getStatus() { return status; } public void setStatus(String value) { status = value; }
    public List<String> getEligiblePlanCodes() { return eligiblePlanCodes; } public void setEligiblePlanCodes(List<String> value) { eligiblePlanCodes = value; }
}
