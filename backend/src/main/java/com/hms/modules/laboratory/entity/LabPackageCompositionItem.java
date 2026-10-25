package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "lab_package_composition_items")
@IdClass(LabPackageCompositionItemId.class)
public class LabPackageCompositionItem {

    @Column(name = "composition_version_id", nullable = true, columnDefinition = "UUID")
    @Id
    private UUID compositionVersionId;

    @Column(name = "test_id", nullable = true, columnDefinition = "UUID")
    @Id
    private UUID testId;

    @Column(name = "test_code_snapshot", nullable = true, columnDefinition = "VARCHAR(100)")
    private String testCodeSnapshot;

    @Column(name = "test_name_snapshot", nullable = true, columnDefinition = "VARCHAR(200)")
    private String testNameSnapshot;

    public LabPackageCompositionItem() { }

    public UUID getCompositionVersionId() { return compositionVersionId; }
    public void setCompositionVersionId(UUID compositionVersionId) { this.compositionVersionId = compositionVersionId; }

    public UUID getTestId() { return testId; }
    public void setTestId(UUID testId) { this.testId = testId; }

    public String getTestCodeSnapshot() { return testCodeSnapshot; }
    public void setTestCodeSnapshot(String testCodeSnapshot) { this.testCodeSnapshot = testCodeSnapshot; }

    public String getTestNameSnapshot() { return testNameSnapshot; }
    public void setTestNameSnapshot(String testNameSnapshot) { this.testNameSnapshot = testNameSnapshot; }
}
