package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "lab_test_masters")
public class LabTestMaster {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id")
    private UUID branchId;
    @Column(name = "deleted_at") private Instant deletedAt;
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }

    @Column(name = "name", nullable = true, columnDefinition = "VARCHAR(200)")
    private String name;

    @Column(name = "code", nullable = true, columnDefinition = "VARCHAR(100)")
    private String code;

    @Column(name = "description", nullable = true, columnDefinition = "TEXT")
    private String description;

    @Column(name = "sample_type_id", nullable = true, columnDefinition = "UUID")
    private UUID sampleTypeId;

    @Column(name = "price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal price;

    @Column(name = "turnaround_minutes", nullable = true, columnDefinition = "INTEGER")
    private Integer turnaroundMinutes;

    @Column(name="category_id") private UUID categoryId;
    @Column(name="billing_unit_id") private UUID billingUnitId;
    @Column(name="turnaround_hours") private java.math.BigDecimal turnaroundHours;
    @Column(name="preparation_instructions") private String preparationInstructions;
    @Column(name="sample_container") private String sampleContainer;
    @Column(name="collection_method") private String collectionMethod;
    @Column(name="patient_preparation") private String patientPreparation;
    @Column(name="fasting_instructions") private String fastingInstructions;
    @Column(name="methodology") private String methodology;
    @Column(name="test_parameters") private String testParameters;
    @Column(name="measurement_units") private String measurementUnits;
    @Column(name="reference_range_config") private String referenceRangeConfig;
    @Column(name="critical_value_policy") private String criticalValuePolicy;
    @Column(name="reporting_department") private String reportingDepartment;
    @Column(name="internal_notes") private String internalNotes;
    @Column(name="priority", length = 30) private String priority;
    @Column(name="created_by") private UUID createdBy;
    @Column(name="updated_by") private UUID updatedBy;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "version", nullable = false, columnDefinition = "INTEGER DEFAULT 1")
    private Integer version;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public LabTestMaster() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public UUID getSampleTypeId() { return sampleTypeId; }
    public void setSampleTypeId(UUID sampleTypeId) { this.sampleTypeId = sampleTypeId; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Integer getTurnaroundMinutes() { return turnaroundMinutes; }
    public void setTurnaroundMinutes(Integer turnaroundMinutes) { this.turnaroundMinutes = turnaroundMinutes; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID value) { categoryId=value; }
    public UUID getBillingUnitId() { return billingUnitId; }
    public void setBillingUnitId(UUID value) { billingUnitId=value; }
    public java.math.BigDecimal getTurnaroundHours() { return turnaroundHours; }
    public void setTurnaroundHours(java.math.BigDecimal value) { turnaroundHours=value; }
    public String getPreparationInstructions() { return preparationInstructions; }
    public void setPreparationInstructions(String value) { preparationInstructions=value; }
    public String getSampleContainer() { return sampleContainer; }
    public void setSampleContainer(String value) { sampleContainer=value; }
    public String getCollectionMethod() { return collectionMethod; }
    public void setCollectionMethod(String value) { collectionMethod=value; }
    public String getPatientPreparation() { return patientPreparation; }
    public void setPatientPreparation(String value) { patientPreparation=value; }
    public String getFastingInstructions() { return fastingInstructions; }
    public void setFastingInstructions(String value) { fastingInstructions=value; }
    public String getMethodology() { return methodology; }
    public void setMethodology(String value) { methodology=value; }
    public String getTestParameters() { return testParameters; }
    public void setTestParameters(String value) { testParameters=value; }
    public String getMeasurementUnits() { return measurementUnits; }
    public void setMeasurementUnits(String value) { measurementUnits=value; }
    public String getReferenceRangeConfig() { return referenceRangeConfig; }
    public void setReferenceRangeConfig(String value) { referenceRangeConfig=value; }
    public String getCriticalValuePolicy() { return criticalValuePolicy; }
    public void setCriticalValuePolicy(String value) { criticalValuePolicy=value; }
    public String getReportingDepartment() { return reportingDepartment; }
    public void setReportingDepartment(String value) { reportingDepartment=value; }
    public String getInternalNotes() { return internalNotes; }
    public void setInternalNotes(String value) { internalNotes=value; }
    public String getPriority() { return priority; }
    public void setPriority(String value) { priority=value; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID value) { createdBy=value; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID value) { updatedBy=value; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

}
