package com.hms.modules.radiology.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "radiology_procedures")
public class RadiologyProcedure {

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

    @Column(name = "category_id", nullable = true, columnDefinition = "UUID")
    private UUID categoryId;

    @Column(name = "name", nullable = true, columnDefinition = "VARCHAR(200)")
    private String name;

    @Column(name = "code", nullable = true, columnDefinition = "VARCHAR(100)")
    private String code;

    @Column(name = "price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal price;

    @Column(name = "duration_minutes", nullable = true, columnDefinition = "INTEGER")
    private Integer durationMinutes;

    @Column(name = "modality_id", nullable = true, columnDefinition = "UUID")
    private UUID modalityId;

    @Column(name = "body_part", nullable = true, columnDefinition = "VARCHAR(100)")
    private String bodyPart;

    @Column(name = "imaging_protocol", nullable = true, columnDefinition = "TEXT")
    private String imagingProtocol;

    @Column(name = "contrast_requirement", nullable = true, columnDefinition = "VARCHAR(50)")
    private String contrastRequirement;

    @Column(name = "patient_preparation", nullable = true, columnDefinition = "TEXT")
    private String patientPreparation;

    @Column(name = "reporting_turnaround", nullable = true, columnDefinition = "VARCHAR(100)")
    private String reportingTurnaround;

    @Column(name = "equipment_requirements", nullable = true, columnDefinition = "TEXT")
    private String equipmentRequirements;

    @Column(name = "reporting_department", nullable = true, columnDefinition = "VARCHAR(100)")
    private String reportingDepartment;

    @Column(name = "safety_flags", nullable = true, columnDefinition = "TEXT")
    private String safetyFlags;

    @Column(name = "eligibility_notes", nullable = true, columnDefinition = "TEXT")
    private String eligibilityNotes;

    @Column(name = "description", nullable = true, columnDefinition = "TEXT")
    private String description;

    @Column(name = "internal_notes", nullable = true, columnDefinition = "TEXT")
    private String internalNotes;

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

    public RadiologyProcedure() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public UUID getModalityId() { return modalityId; }
    public void setModalityId(UUID modalityId) { this.modalityId = modalityId; }
    public String getBodyPart() { return bodyPart; }
    public void setBodyPart(String bodyPart) { this.bodyPart = bodyPart; }
    public String getImagingProtocol() { return imagingProtocol; }
    public void setImagingProtocol(String imagingProtocol) { this.imagingProtocol = imagingProtocol; }
    public String getContrastRequirement() { return contrastRequirement; }
    public void setContrastRequirement(String contrastRequirement) { this.contrastRequirement = contrastRequirement; }
    public String getPatientPreparation() { return patientPreparation; }
    public void setPatientPreparation(String patientPreparation) { this.patientPreparation = patientPreparation; }
    public String getReportingTurnaround() { return reportingTurnaround; }
    public void setReportingTurnaround(String reportingTurnaround) { this.reportingTurnaround = reportingTurnaround; }
    public String getEquipmentRequirements() { return equipmentRequirements; }
    public void setEquipmentRequirements(String equipmentRequirements) { this.equipmentRequirements = equipmentRequirements; }
    public String getReportingDepartment() { return reportingDepartment; }
    public void setReportingDepartment(String reportingDepartment) { this.reportingDepartment = reportingDepartment; }
    public String getSafetyFlags() { return safetyFlags; }
    public void setSafetyFlags(String safetyFlags) { this.safetyFlags = safetyFlags; }
    public String getEligibilityNotes() { return eligibilityNotes; }
    public void setEligibilityNotes(String eligibilityNotes) { this.eligibilityNotes = eligibilityNotes; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getInternalNotes() { return internalNotes; }
    public void setInternalNotes(String internalNotes) { this.internalNotes = internalNotes; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

}
