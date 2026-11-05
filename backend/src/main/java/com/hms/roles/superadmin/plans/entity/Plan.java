package com.hms.roles.superadmin.plans.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.List;

import com.hms.common.persistence.ApplicationAssignedUuidAuditEntity;
import com.hms.roles.superadmin.company.entity.Company;
@Entity
@Table(name = "plans", uniqueConstraints = @UniqueConstraint(
        name = "uq_plans_company_code", columnNames = {"company_id", "code"}))
public class Plan extends ApplicationAssignedUuidAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_plans_company"))
    private Company company;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "billing_cycle", nullable = false, length = 30)
    private String billingCycle;
    @Column(name = "duration_months")
    private Integer durationMonths;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal price;

    @Column(name = "yearly_price", precision = 19, scale = 4)
    private BigDecimal yearlyPrice;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> modules;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = false, columnDefinition = "CHAR(3)")
    private String currencyCode;

    @Column(name = "trial_days", nullable = false)
    private Integer trialDays;

    @Column(name = "monthly_visit_limit")
    private Integer monthlyVisitLimit;

    @Column(name = "user_limit")
    private Integer userLimit;

    @Column(name = "branch_id", columnDefinition = "UUID")
    private java.util.UUID branchId;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false, length = 30)
    private String category = "STANDARD";
    @Column(name = "setup_fee", precision = 19, scale = 4)
    private BigDecimal setupFee;
    @Column(name = "discount_percent", precision = 5, scale = 2)
    private BigDecimal discountPercent;
    @Column(name = "tax_percent", precision = 5, scale = 2)
    private BigDecimal taxPercent;
    @Column(name = "grace_period_days")
    private Integer gracePeriodDays;
    @Column(name = "yearly_visit_limit")
    private Integer yearlyVisitLimit;
    @Column(name = "storage_limit_gb", nullable = false)
    private Integer storageLimitGb = 1;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getBillingCycle() { return billingCycle; }
    public void setBillingCycle(String billingCycle) { this.billingCycle = billingCycle; }
    public Integer getDurationMonths() { return durationMonths; }
    public void setDurationMonths(Integer durationMonths) { this.durationMonths = durationMonths; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getYearlyPrice() { return yearlyPrice; }
    public void setYearlyPrice(BigDecimal yearlyPrice) { this.yearlyPrice = yearlyPrice; }
    public List<String> getModules() { return modules; }
    public void setModules(List<String> modules) { this.modules = modules; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public Integer getTrialDays() { return trialDays; }
    public void setTrialDays(Integer trialDays) { this.trialDays = trialDays; }

    public Integer getMonthlyVisitLimit() { return monthlyVisitLimit; }
    public void setMonthlyVisitLimit(Integer monthlyVisitLimit) { this.monthlyVisitLimit = monthlyVisitLimit; }

    public Integer getUserLimit() { return userLimit; }
    public void setUserLimit(Integer userLimit) { this.userLimit = userLimit; }

    public java.util.UUID getBranchId() { return branchId; }
    public void setBranchId(java.util.UUID branchId) { this.branchId = branchId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public BigDecimal getSetupFee() { return setupFee; }
    public void setSetupFee(BigDecimal setupFee) { this.setupFee = setupFee; }
    public BigDecimal getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(BigDecimal value) { this.discountPercent = value; }
    public BigDecimal getTaxPercent() { return taxPercent; }
    public void setTaxPercent(BigDecimal value) { this.taxPercent = value; }
    public Integer getGracePeriodDays() { return gracePeriodDays; }
    public void setGracePeriodDays(Integer value) { this.gracePeriodDays = value; }
    public Integer getYearlyVisitLimit() { return yearlyVisitLimit; }
    public void setYearlyVisitLimit(Integer value) { this.yearlyVisitLimit = value; }
    public Integer getStorageLimitGb() { return storageLimitGb; }
    public void setStorageLimitGb(Integer value) { this.storageLimitGb = value; }
}
