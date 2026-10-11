package com.hms.organization;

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

@Entity
@Table(name = "organizations", uniqueConstraints = @UniqueConstraint(
        name = "uq_organizations_company_code", columnNames = {"company_id", "code"}))
public class Organization extends ApplicationAssignedUuidAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_organizations_company"))
    private Company company;

    @Column(nullable = false, length = 250)
    private String name;

    @Column(name = "legal_name", length = 300)
    private String legalName;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(name = "registration_number", length = 100)
    private String registrationNumber;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "address_line1", length = 255)
    private String addressLine1;

    @Column(name = "address_line2", length = 255)
    private String addressLine2;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String country;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(nullable = false, length = 100)
    private String timezone;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = false, columnDefinition = "CHAR(3)")
    private String currencyCode;

    @Column(nullable = false, length = 30)
    private String status;
}
