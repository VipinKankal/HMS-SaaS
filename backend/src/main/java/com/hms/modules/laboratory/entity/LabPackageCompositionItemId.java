package com.hms.modules.laboratory.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class LabPackageCompositionItemId implements Serializable {

    private UUID compositionVersionId;
    private UUID testId;

    public LabPackageCompositionItemId() { }

    public LabPackageCompositionItemId(UUID compositionVersionId, UUID testId) {
        this.compositionVersionId = compositionVersionId;
        this.testId = testId;
    }

    public UUID getCompositionVersionId() { return compositionVersionId; }
    public void setCompositionVersionId(UUID compositionVersionId) { this.compositionVersionId = compositionVersionId; }

    public UUID getTestId() { return testId; }
    public void setTestId(UUID testId) { this.testId = testId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LabPackageCompositionItemId that)) return false;
        return Objects.equals(compositionVersionId, that.compositionVersionId) && Objects.equals(testId, that.testId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(compositionVersionId, testId);
    }
}
