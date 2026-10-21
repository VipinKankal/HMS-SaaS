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
@Table(name = "lab_result_values")
public class LabResultValue {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "lab_result_id", nullable = true, columnDefinition = "UUID")
    private UUID labResultId;

    @Column(name = "parameter_name", nullable = true, columnDefinition = "VARCHAR(200)")
    private String parameterName;

    @Column(name = "value_text", nullable = true, columnDefinition = "TEXT")
    private String valueText;

    @Column(name = "numeric_value", nullable = true, columnDefinition = "NUMERIC(19,6)")
    private BigDecimal numericValue;

    @Column(name = "unit", nullable = true, columnDefinition = "VARCHAR(50)")
    private String unit;

    @Column(name = "reference_range", nullable = true, columnDefinition = "VARCHAR(200)")
    private String referenceRange;

    @Column(name = "abnormal_flag", nullable = true, columnDefinition = "VARCHAR(30)")
    private String abnormalFlag;

    @Column(name = "sequence_number", nullable = true, columnDefinition = "INTEGER")
    private Integer sequenceNumber;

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

    public LabResultValue() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getLabResultId() { return labResultId; }
    public void setLabResultId(UUID labResultId) { this.labResultId = labResultId; }

    public String getParameterName() { return parameterName; }
    public void setParameterName(String parameterName) { this.parameterName = parameterName; }

    public String getValueText() { return valueText; }
    public void setValueText(String valueText) { this.valueText = valueText; }

    public BigDecimal getNumericValue() { return numericValue; }
    public void setNumericValue(BigDecimal numericValue) { this.numericValue = numericValue; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getReferenceRange() { return referenceRange; }
    public void setReferenceRange(String referenceRange) { this.referenceRange = referenceRange; }

    public String getAbnormalFlag() { return abnormalFlag; }
    public void setAbnormalFlag(String abnormalFlag) { this.abnormalFlag = abnormalFlag; }

    public Integer getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(Integer sequenceNumber) { this.sequenceNumber = sequenceNumber; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}