package com.hms.modules.patientbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "patient_refund_receipts")
public class PatientRefundReceipt {

    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    private UUID id;

    @Column(name = "patient_refund_id", nullable = false, columnDefinition = "UUID")
    private UUID patientRefundId;

    @Column(name = "patient_bill_id", nullable = false, columnDefinition = "UUID")
    private UUID patientBillId;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "receipt_number", nullable = false, columnDefinition = "VARCHAR(100)")
    private String receiptNumber;

    @Column(name = "processed_by", columnDefinition = "UUID")
    private UUID processedBy;

    @Column(name = "issued_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant issuedAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientRefundId() { return patientRefundId; }
    public void setPatientRefundId(UUID patientRefundId) { this.patientRefundId = patientRefundId; }

    public UUID getPatientBillId() { return patientBillId; }
    public void setPatientBillId(UUID patientBillId) { this.patientBillId = patientBillId; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public String getReceiptNumber() { return receiptNumber; }
    public void setReceiptNumber(String receiptNumber) { this.receiptNumber = receiptNumber; }

    public UUID getProcessedBy() { return processedBy; }
    public void setProcessedBy(UUID processedBy) { this.processedBy = processedBy; }

    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
