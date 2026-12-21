package com.hms.modules.patientbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "patient_refunds")
public class PatientRefund {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_payment_id", nullable = true, columnDefinition = "UUID")
    private UUID patientPaymentId;

    @Column(name = "patient_bill_id", nullable = true, columnDefinition = "UUID")
    private UUID patientBillId;

    @Column(name = "refund_method_id", nullable = true, columnDefinition = "UUID")
    private UUID refundMethodId;

    @Column(name = "amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal amount;

    @Column(name = "reason", nullable = true, columnDefinition = "VARCHAR(500)")
    private String reason;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "requested_by", nullable = true, columnDefinition = "UUID")
    private UUID requestedBy;

    @Column(name = "approved_by", nullable = true, columnDefinition = "UUID")
    private UUID approvedBy;

    @Column(name = "approved_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant approvedAt;

    @Column(name = "processed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant processedAt;

    @Column(name = "execution_method", nullable = true, columnDefinition = "VARCHAR(24)")
    private String executionMethod;

    @Column(name = "executed_amount", nullable = true, precision = 19, scale = 4)
    private BigDecimal executedAmount;

    @Column(name = "execution_reference", nullable = true, columnDefinition = "VARCHAR(255)")
    private String executionReference;

    @Column(name = "execution_notes", nullable = true, columnDefinition = "VARCHAR(500)")
    private String executionNotes;

    @Column(name = "processed_by", nullable = true, columnDefinition = "UUID")
    private UUID processedBy;

    @Column(name = "processed_by_name", nullable = true, columnDefinition = "VARCHAR(200)")
    private String processedByName;

    @Column(name = "processed_by_role", nullable = true, columnDefinition = "VARCHAR(500)")
    private String processedByRole;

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

    public PatientRefund() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientPaymentId() { return patientPaymentId; }
    public void setPatientPaymentId(UUID patientPaymentId) { this.patientPaymentId = patientPaymentId; }

    public UUID getPatientBillId() { return patientBillId; }
    public void setPatientBillId(UUID patientBillId) { this.patientBillId = patientBillId; }

    public UUID getRefundMethodId() { return refundMethodId; }
    public void setRefundMethodId(UUID refundMethodId) { this.refundMethodId = refundMethodId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getRequestedBy() { return requestedBy; }
    public void setRequestedBy(UUID requestedBy) { this.requestedBy = requestedBy; }

    public UUID getApprovedBy() { return approvedBy; }
    public void setApprovedBy(UUID approvedBy) { this.approvedBy = approvedBy; }

    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }

    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }

    public String getExecutionMethod() { return executionMethod; }
    public void setExecutionMethod(String executionMethod) { this.executionMethod = executionMethod; }

    public BigDecimal getExecutedAmount() { return executedAmount; }
    public void setExecutedAmount(BigDecimal executedAmount) { this.executedAmount = executedAmount; }

    public String getExecutionReference() { return executionReference; }
    public void setExecutionReference(String executionReference) { this.executionReference = executionReference; }

    public String getExecutionNotes() { return executionNotes; }
    public void setExecutionNotes(String executionNotes) { this.executionNotes = executionNotes; }

    public UUID getProcessedBy() { return processedBy; }
    public void setProcessedBy(UUID processedBy) { this.processedBy = processedBy; }

    public String getProcessedByName() { return processedByName; }
    public void setProcessedByName(String processedByName) { this.processedByName = processedByName; }

    public String getProcessedByRole() { return processedByRole; }
    public void setProcessedByRole(String processedByRole) { this.processedByRole = processedByRole; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}