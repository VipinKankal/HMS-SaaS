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

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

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

    public LabTestMaster() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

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

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}