package com.hms.roles.superadmin.plans.entity;

import com.hms.roles.superadmin.features.entity.Feature;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.hms.common.persistence.ApplicationAssignedUuidAuditEntity;
@Entity
@Table(name = "plan_features", uniqueConstraints = @UniqueConstraint(
        name = "uq_plan_features_plan_feature", columnNames = {"plan_id", "feature_id"}))
public class PlanFeature extends ApplicationAssignedUuidAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_plan_features_plan"))
    private Plan plan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "feature_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_plan_features_feature"))
    private Feature feature;

    @Column(nullable = false)
    private Boolean enabled;

    @Column(name = "limits_json", columnDefinition = "JSONB")
    @JdbcTypeCode(SqlTypes.JSON)
    private String limitsJson;

    public Plan getPlan() { return plan; }
    public void setPlan(Plan plan) { this.plan = plan; }

    public Feature getFeature() { return feature; }
    public void setFeature(Feature feature) { this.feature = feature; }

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public String getLimitsJson() { return limitsJson; }
    public void setLimitsJson(String limitsJson) { this.limitsJson = limitsJson; }
}
