CREATE TABLE patient_refund_receipts (
    id UUID NOT NULL,
    patient_refund_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    receipt_number VARCHAR(100) NOT NULL,
    processed_by UUID,
    issued_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_patient_refund_receipts PRIMARY KEY (id),
    CONSTRAINT uq_patient_refund_receipts_refund UNIQUE (patient_refund_id),
    CONSTRAINT uq_patient_refund_receipts_number
        UNIQUE (organization_id, branch_id, receipt_number),
    CONSTRAINT fk_patient_refund_receipts_refund
        FOREIGN KEY (patient_refund_id) REFERENCES patient_refunds (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_patient_refund_receipts_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_patient_refund_receipts_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE
);

CREATE INDEX idx_patient_refund_receipts_scope_issued
    ON patient_refund_receipts (organization_id, branch_id, issued_at DESC);
