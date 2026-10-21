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
@Table(name = "patient_payment_transactions")
public class PatientPaymentTransaction {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_payment_id", nullable = true, columnDefinition = "UUID")
    private UUID patientPaymentId;

    @Column(name = "gateway_name", nullable = true, columnDefinition = "VARCHAR(100)")
    private String gatewayName;

    @Column(name = "transaction_reference", nullable = true, columnDefinition = "VARCHAR(255)")
    private String transactionReference;

    @Column(name = "reference_number", nullable = true, columnDefinition = "VARCHAR(50)")
    private String referenceNumber;

    @Column(name = "gateway_request_id", nullable = true, columnDefinition = "VARCHAR(255)")
    private String gatewayRequestId;

    @Column(name = "gateway_response_code", nullable = true, columnDefinition = "VARCHAR(100)")
    private String gatewayResponseCode;

    @Column(name = "amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal amount;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "initiated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant initiatedAt;

    @Column(name = "completed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant completedAt;

    @Column(name = "failure_reason", nullable = true, columnDefinition = "TEXT")
    private String failureReason;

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

    public PatientPaymentTransaction() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientPaymentId() { return patientPaymentId; }
    public void setPatientPaymentId(UUID patientPaymentId) { this.patientPaymentId = patientPaymentId; }

    public String getGatewayName() { return gatewayName; }
    public void setGatewayName(String gatewayName) { this.gatewayName = gatewayName; }

    public String getTransactionReference() { return transactionReference; }
    public void setTransactionReference(String transactionReference) { this.transactionReference = transactionReference; }

    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }

    public String getGatewayRequestId() { return gatewayRequestId; }
    public void setGatewayRequestId(String gatewayRequestId) { this.gatewayRequestId = gatewayRequestId; }

    public String getGatewayResponseCode() { return gatewayResponseCode; }
    public void setGatewayResponseCode(String gatewayResponseCode) { this.gatewayResponseCode = gatewayResponseCode; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getInitiatedAt() { return initiatedAt; }
    public void setInitiatedAt(Instant initiatedAt) { this.initiatedAt = initiatedAt; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}