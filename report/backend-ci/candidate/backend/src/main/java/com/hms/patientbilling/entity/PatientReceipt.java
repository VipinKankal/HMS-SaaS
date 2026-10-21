package com.hms.modules.patientbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "patient_receipts")
public class PatientReceipt {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_payment_id", nullable = true, columnDefinition = "UUID")
    private UUID patientPaymentId;

    @Column(name = "receipt_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String receiptNumber;

    @Column(name = "document_id", nullable = true, columnDefinition = "UUID")
    private UUID documentId;

    @Column(name = "issued_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant issuedAt;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public PatientReceipt() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientPaymentId() { return patientPaymentId; }
    public void setPatientPaymentId(UUID patientPaymentId) { this.patientPaymentId = patientPaymentId; }

    public String getReceiptNumber() { return receiptNumber; }
    public void setReceiptNumber(String receiptNumber) { this.receiptNumber = receiptNumber; }

    public UUID getDocumentId() { return documentId; }
    public void setDocumentId(UUID documentId) { this.documentId = documentId; }

    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

}