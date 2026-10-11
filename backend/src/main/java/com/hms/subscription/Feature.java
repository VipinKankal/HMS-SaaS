package com.hms.subscription;

import com.hms.common.persistence.ApplicationAssignedUuidAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "features", uniqueConstraints = @UniqueConstraint(name = "uq_features_code", columnNames = "code"))
public class Feature extends ApplicationAssignedUuidAuditEntity {

    @Column(nullable = false, length = 100)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 100)
    private String category;

    @Column(nullable = false, length = 30)
    private String status;
}
