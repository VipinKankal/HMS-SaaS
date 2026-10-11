package com.hms.subscription;

import com.hms.common.persistence.ApplicationAssignedUuidAuditEntity;
import com.hms.company.Company;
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

    @Column(nullable = false, length = 30)
    private String status;
}
