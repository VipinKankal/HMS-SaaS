package com.hms.modules.caretemplate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "care_template_medicines")
public class CareTemplateMedicine {
    @Id
    @Column(nullable = false, columnDefinition = "UUID")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "care_template_id", nullable = false)
    private CareTemplate careTemplate;

    @Column(name = "medicine_name", nullable = false, length = 160)
    private String medicineName;

    @Column(length = 64)
    private String dose;

    @Column(length = 64)
    private String frequency;

    @Column(name = "duration_value")
    private Integer durationValue;

    @Column(name = "duration_unit", length = 20)
    private String durationUnit;

    @Column(name = "food_timing", length = 20)
    private String foodTiming;

    @Column(precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @PrePersist
    void assignId() {
        if (id == null) id = UUID.randomUUID();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public CareTemplate getCareTemplate() { return careTemplate; }
    public void setCareTemplate(CareTemplate careTemplate) { this.careTemplate = careTemplate; }
    public String getMedicineName() { return medicineName; }
    public void setMedicineName(String medicineName) { this.medicineName = medicineName; }
    public String getDose() { return dose; }
    public void setDose(String dose) { this.dose = dose; }
    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }
    public Integer getDurationValue() { return durationValue; }
    public void setDurationValue(Integer durationValue) { this.durationValue = durationValue; }
    public String getDurationUnit() { return durationUnit; }
    public void setDurationUnit(String durationUnit) { this.durationUnit = durationUnit; }
    public String getFoodTiming() { return foodTiming; }
    public void setFoodTiming(String foodTiming) { this.foodTiming = foodTiming; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
