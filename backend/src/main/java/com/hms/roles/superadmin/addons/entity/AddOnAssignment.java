package com.hms.roles.superadmin.addons.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscription_add_on_assignments", uniqueConstraints = @UniqueConstraint(name = "uq_subscription_add_on_assignment", columnNames = {"subscription_id", "add_on_id"}))
public class AddOnAssignment {
    @Id private UUID id;
    @Column(name = "subscription_id", nullable = false) private UUID subscriptionId;
    @Column(name = "add_on_id", nullable = false) private UUID addOnId;
    @Column(nullable = false, length = 30) private String status;
    @Column(name = "price_snapshot", nullable = false, precision = 19, scale = 4) private BigDecimal priceSnapshot;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    public UUID getId(){return id;} public void setId(UUID v){id=v;}
    public UUID getSubscriptionId(){return subscriptionId;} public void setSubscriptionId(UUID v){subscriptionId=v;}
    public UUID getAddOnId(){return addOnId;} public void setAddOnId(UUID v){addOnId=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public BigDecimal getPriceSnapshot(){return priceSnapshot;} public void setPriceSnapshot(BigDecimal v){priceSnapshot=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
    public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
}
