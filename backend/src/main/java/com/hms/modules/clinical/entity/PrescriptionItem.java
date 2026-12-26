package com.hms.modules.clinical.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "prescription_items")
public class PrescriptionItem {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "prescription_id", nullable = true, columnDefinition = "UUID")
    private UUID prescriptionId;

    @Column(name = "medicine_name", nullable = true, columnDefinition = "VARCHAR(250)")
    private String medicineName;

    @Column(name = "dosage", nullable = true, columnDefinition = "VARCHAR(100)")
    private String dosage;

    @Column(name = "frequency", nullable = true, columnDefinition = "VARCHAR(100)")
    private String frequency;

    @Column(name = "route", nullable = true, columnDefinition = "VARCHAR(100)")
    private String route;

    @Column(name = "duration_value", nullable = true, columnDefinition = "INTEGER")
    private Integer durationValue;

    @Column(name = "duration_unit", nullable = true, columnDefinition = "VARCHAR(30)")
    private String durationUnit;

    @Column(name = "food_timing", length = 100)
    private String foodTiming;

    @Column(name = "quantity", nullable = true, columnDefinition = "NUMERIC(12,3)")
    private BigDecimal quantity;

    @Column(name = "instructions", nullable = true, columnDefinition = "TEXT")
    private String instructions;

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

    public PrescriptionItem() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(UUID prescriptionId) { this.prescriptionId = prescriptionId; }

    public String getMedicineName() { return medicineName; }
    public void setMedicineName(String medicineName) { this.medicineName = medicineName; }

    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }

    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }

    public String getRoute() { return route; }
    public void setRoute(String route) { this.route = route; }

    public Integer getDurationValue() { return durationValue; }
    public void setDurationValue(Integer durationValue) { this.durationValue = durationValue; }

    public String getDurationUnit() { return durationUnit; }
    public void setDurationUnit(String durationUnit) { this.durationUnit = durationUnit; }

    public String getFoodTiming() { return foodTiming; }
    public void setFoodTiming(String foodTiming) { this.foodTiming = foodTiming; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}