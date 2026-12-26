package com.hms.modules.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "patients")
public class Patient {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "uhid", nullable = false, columnDefinition = "VARCHAR(100)")
    private String uhid;

    @Column(name = "first_name", nullable = false, columnDefinition = "VARCHAR(100)")
    private String firstName;

    @Column(name = "middle_name", nullable = true, columnDefinition = "VARCHAR(100)")
    private String middleName;

    @Column(name = "last_name", nullable = true, columnDefinition = "VARCHAR(100)")
    private String lastName;

    @Column(name = "date_of_birth", nullable = true, columnDefinition = "DATE")
    private LocalDate dateOfBirth;

    @Column(name = "gender_id", nullable = true, columnDefinition = "UUID")
    private UUID genderId;

    @Column(name = "blood_group_id", nullable = true, columnDefinition = "UUID")
    private UUID bloodGroupId;

    @Column(name = "marital_status", nullable = true, columnDefinition = "VARCHAR(50)")
    private String maritalStatus;

    @Column(name = "occupation", nullable = true, columnDefinition = "VARCHAR(150)")
    private String occupation;

    @Column(name = "branch_id") private UUID branchId;
    @Column(name = "registered_by") private UUID registeredBy;
    @Column(name = "estimated_age_years") private Integer estimatedAgeYears;
    @Column(name = "address_line") private String addressLine;
    @Column(name = "city") private String city;
    @Column(name = "state") private String state;
    @Column(name = "pin_code") private String pinCode;
    @Column(name = "emergency_contact_name") private String emergencyContactName;
    @Column(name = "emergency_contact_number") private String emergencyContactNumber;
    @Column(name = "emergency_contact_relationship") private String emergencyContactRelationship;
    @Column(name = "guardian_name") private String guardianName;
    @Column(name = "registration_path") private String registrationPath;
    @Column(name = "registration_mode", nullable = false, columnDefinition = "VARCHAR(30)")
    private String registrationMode;

    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "deceased_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant deceasedAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @OneToMany(mappedBy = "patient")
    private List<PatientContact> contacts;

    @OneToMany(mappedBy = "patient")
    private List<PatientIdentifier> identifiers;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (registrationMode == null) {
            registrationMode = "STANDARD";
        }
    }

    public Patient() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public String getUhid() { return uhid; }
    public void setUhid(String uhid) { this.uhid = uhid; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getMiddleName() { return middleName; }
    public void setMiddleName(String middleName) { this.middleName = middleName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public UUID getGenderId() { return genderId; }
    public void setGenderId(UUID genderId) { this.genderId = genderId; }

    public UUID getBloodGroupId() { return bloodGroupId; }
    public void setBloodGroupId(UUID bloodGroupId) { this.bloodGroupId = bloodGroupId; }

    public String getMaritalStatus() { return maritalStatus; }
    public void setMaritalStatus(String maritalStatus) { this.maritalStatus = maritalStatus; }

    public String getOccupation() { return occupation; }
    public void setOccupation(String occupation) { this.occupation = occupation; }
    public UUID getBranchId() { return branchId; } public void setBranchId(UUID v) { branchId=v; }
    public UUID getRegisteredBy() { return registeredBy; } public void setRegisteredBy(UUID v) { registeredBy=v; }
    public Integer getEstimatedAgeYears() { return estimatedAgeYears; } public void setEstimatedAgeYears(Integer v) { estimatedAgeYears=v; }
    public String getAddressLine() { return addressLine; } public void setAddressLine(String v) { addressLine=v; }
    public String getCity() { return city; } public void setCity(String v) { city=v; }
    public String getState() { return state; } public void setState(String v) { state=v; }
    public String getPinCode() { return pinCode; } public void setPinCode(String v) { pinCode=v; }
    public String getEmergencyContactName() { return emergencyContactName; } public void setEmergencyContactName(String v) { emergencyContactName=v; }
    public String getEmergencyContactNumber() { return emergencyContactNumber; } public void setEmergencyContactNumber(String v) { emergencyContactNumber=v; }
    public String getEmergencyContactRelationship() { return emergencyContactRelationship; } public void setEmergencyContactRelationship(String v) { emergencyContactRelationship=v; }
    public String getGuardianName() { return guardianName; } public void setGuardianName(String v) { guardianName=v; }
    public String getRegistrationPath() { return registrationPath; } public void setRegistrationPath(String v) { registrationPath=v; }
    public String getRegistrationMode() { return registrationMode; } public void setRegistrationMode(String v) { registrationMode=v; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getDeceasedAt() { return deceasedAt; }
    public void setDeceasedAt(Instant deceasedAt) { this.deceasedAt = deceasedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
