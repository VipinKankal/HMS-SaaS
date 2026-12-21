package com.hms.modules.radiology.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "radiology_orders")
public class RadiologyOrder {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "opd_visit_id", nullable = true, columnDefinition = "UUID")
    private UUID opdVisitId;

    @Column(name = "admission_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionId;

    @Column(name = "procedure_id", nullable = true, columnDefinition = "UUID")
    private UUID procedureId;

    @Column(name = "ordered_by", nullable = true, columnDefinition = "UUID")
    private UUID orderedBy;

    @Column(name = "accession_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String accessionNumber;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "priority", nullable = true, columnDefinition = "VARCHAR(50)")
    private String priority;

    @Column(name = "clinical_indication", nullable = true, columnDefinition = "TEXT")
    private String clinicalIndication;

    @Column(name = "ordered_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant orderedAt;

    @Column(name = "displayed_booking_at", nullable = true, columnDefinition = "TIMESTAMP WITHOUT TIME ZONE")
    private LocalDateTime displayedBookingAt;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public RadiologyOrder() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getOpdVisitId() { return opdVisitId; }
    public void setOpdVisitId(UUID opdVisitId) { this.opdVisitId = opdVisitId; }

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }

    public UUID getProcedureId() { return procedureId; }
    public void setProcedureId(UUID procedureId) { this.procedureId = procedureId; }

    public UUID getOrderedBy() { return orderedBy; }
    public void setOrderedBy(UUID orderedBy) { this.orderedBy = orderedBy; }

    public String getAccessionNumber() { return accessionNumber; }
    public void setAccessionNumber(String accessionNumber) { this.accessionNumber = accessionNumber; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getClinicalIndication() { return clinicalIndication; }
    public void setClinicalIndication(String clinicalIndication) { this.clinicalIndication = clinicalIndication; }

    public Instant getOrderedAt() { return orderedAt; }
    public void setOrderedAt(Instant orderedAt) { this.orderedAt = orderedAt; }

    public LocalDateTime getDisplayedBookingAt() { return displayedBookingAt; }
    public void setDisplayedBookingAt(LocalDateTime displayedBookingAt) {
        this.displayedBookingAt = displayedBookingAt;
    }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}