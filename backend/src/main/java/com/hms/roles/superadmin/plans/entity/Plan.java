package com.hms.roles.superadmin.plans.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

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

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal price;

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

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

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
}
