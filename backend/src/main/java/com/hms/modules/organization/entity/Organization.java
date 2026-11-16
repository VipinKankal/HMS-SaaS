package com.hms.modules.organization.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.hms.common.persistence.ApplicationAssignedUuidAuditEntity;
@Entity
@Table(name = "organizations", uniqueConstraints = @UniqueConstraint(
        name = "uq_organizations_code", columnNames = {"code"}))
public class Organization extends ApplicationAssignedUuidAuditEntity {

    public static final String REGISTRATION_COMPLETED = "COMPLETED";
    public static final String SETUP_PENDING = "SETUP_PENDING";
    public static final String SETUP_COMPLETED = "SETUP_COMPLETED";

    @Column(nullable = false, length = 250)
    private String name;

    @Column(name = "legal_name", length = 300)
    private String legalName;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 63, unique = true)
    private String slug;

    @Column(name = "registration_number", length = 100)
    private String registrationNumber;

    @Column(name = "hospital_type", length = 30)
    private String hospitalType;

    @Column(name = "established_year")
    private Integer establishedYear;

    @Column(name = "gstin", length = 30)
    private String gstin;

    @Column(name = "website", length = 255)
    private String website;

    @Column(name = "owner_name", length = 200)
    private String ownerName;

    @Column(name = "owner_email", length = 255)
    private String ownerEmail;

    @Column(name = "owner_mobile", length = 30)
    private String ownerMobile;

    @Column(name = "registration_notes", length = 4000)
    private String registrationNotes;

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

    @Column(name = "registration_status", nullable = false, length = 20)
    private String registrationStatus = REGISTRATION_COMPLETED;

    @Column(name = "hospital_setup_status", nullable = false, length = 30)
    private String hospitalSetupStatus = SETUP_PENDING;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }
    public String getHospitalType() { return hospitalType; }
    public void setHospitalType(String hospitalType) { this.hospitalType = hospitalType; }
    public Integer getEstablishedYear() { return establishedYear; }
    public void setEstablishedYear(Integer establishedYear) { this.establishedYear = establishedYear; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getOwnerEmail() { return ownerEmail; }
    public void setOwnerEmail(String ownerEmail) { this.ownerEmail = ownerEmail; }
    public String getOwnerMobile() { return ownerMobile; }
    public void setOwnerMobile(String ownerMobile) { this.ownerMobile = ownerMobile; }
    public String getRegistrationNotes() { return registrationNotes; }
    public void setRegistrationNotes(String registrationNotes) { this.registrationNotes = registrationNotes; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddressLine1() { return addressLine1; }
    public void setAddressLine1(String addressLine1) { this.addressLine1 = addressLine1; }

    public String getAddressLine2() { return addressLine2; }
    public void setAddressLine2(String addressLine2) { this.addressLine2 = addressLine2; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRegistrationStatus() { return registrationStatus; }
    public void setRegistrationStatus(String registrationStatus) { this.registrationStatus = registrationStatus; }
    public String getHospitalSetupStatus() { return hospitalSetupStatus; }
    public void setHospitalSetupStatus(String hospitalSetupStatus) { this.hospitalSetupStatus = hospitalSetupStatus; }
}
