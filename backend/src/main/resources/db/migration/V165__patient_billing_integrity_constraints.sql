DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM patient_bills b
        WHERE (b.organization_id IS NOT NULL AND NOT EXISTS (
                   SELECT 1 FROM organizations o WHERE o.id = b.organization_id))
           OR (b.branch_id IS NOT NULL AND NOT EXISTS (
                   SELECT 1 FROM branches br WHERE br.id = b.branch_id))
           OR (b.patient_id IS NOT NULL AND NOT EXISTS (
                   SELECT 1 FROM patients p WHERE p.id = b.patient_id))
           OR (b.organization_id IS NOT NULL AND b.branch_id IS NOT NULL AND NOT EXISTS (
                   SELECT 1 FROM branches br
                   WHERE br.id = b.branch_id AND br.organization_id = b.organization_id))
           OR (b.organization_id IS NOT NULL AND b.patient_id IS NOT NULL AND NOT EXISTS (
                   SELECT 1 FROM patients p
                   WHERE p.id = b.patient_id AND p.organization_id = b.organization_id))
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: a patient bill has invalid organization, branch, or patient scope';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_bills b
        LEFT JOIN appointments a ON a.id = b.appointment_id
        WHERE b.appointment_id IS NOT NULL
          AND (a.id IS NULL
            OR b.organization_id IS NULL
            OR b.branch_id IS NULL
            OR b.patient_id IS NULL
            OR b.organization_id IS DISTINCT FROM a.organization_id
            OR b.branch_id IS DISTINCT FROM a.branch_id
            OR b.patient_id IS DISTINCT FROM a.patient_id)
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: appointment bill scope does not match its appointment';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_payments p
        LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE p.patient_bill_id IS NOT NULL
          AND (b.id IS NULL OR (p.patient_id IS NOT NULL
              AND p.patient_id IS DISTINCT FROM b.patient_id))
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: a payment has an orphan bill or mismatched patient';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_payment_transactions t
        LEFT JOIN patient_payments p ON p.id = t.patient_payment_id
        WHERE t.patient_payment_id IS NOT NULL AND p.id IS NULL
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: an orphan payment transaction exists';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_refunds r
        LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
        WHERE r.patient_payment_id IS NOT NULL AND p.id IS NULL
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: an orphan refund exists';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_receipts r
        LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
        LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE p.id IS NULL OR b.id IS NULL
           OR b.organization_id IS NULL OR b.branch_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: an original receipt cannot be assigned a bill tenant scope';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_receipts r
        JOIN patient_payments p ON p.id = r.patient_payment_id
        JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE r.receipt_number IS NOT NULL
        GROUP BY b.organization_id, b.branch_id, r.receipt_number
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: original receipt numbers collide within organization and branch';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_bills
        WHERE appointment_id IS NOT NULL
        GROUP BY appointment_id
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: duplicate appointment bills exist';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_refund_receipts rr
        LEFT JOIN patient_refunds r ON r.id = rr.patient_refund_id
        LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
        LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE r.id IS NULL OR p.id IS NULL OR b.id IS NULL
           OR rr.organization_id IS DISTINCT FROM b.organization_id
           OR rr.branch_id IS DISTINCT FROM b.branch_id
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: a refund receipt is orphaned or has mismatched tenant scope';
    END IF;

    IF EXISTS (
        SELECT 1 FROM patient_payments p
        LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE p.mixed_collection_id IS NOT NULL
        GROUP BY p.mixed_collection_id
        HAVING count(DISTINCT p.patient_bill_id) > 1
            OR count(DISTINCT p.currency_code) > 1
            OR count(DISTINCT b.organization_id) > 1
            OR count(DISTINCT b.branch_id) > 1
            OR count(*) FILTER (WHERE p.patient_bill_id IS NULL) > 0
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: a mixed collection spans bills, tenants, or currencies';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM patient_payments p
        JOIN patient_refunds r ON r.patient_payment_id = p.id
            AND r.status IN ('APPROVED', 'PROCESSED')
        GROUP BY p.id, p.amount, p.status
        HAVING p.status IS NULL OR p.status NOT IN ('SUCCESS', 'COMPLETED')
            OR p.amount IS NULL
            OR count(*) FILTER (WHERE r.amount IS NULL OR r.amount <= 0) > 0
            OR sum(r.amount) > p.amount
    ) THEN
        RAISE EXCEPTION 'V165 preflight failed: committed refunds exceed a successful payment';
    END IF;
END $$;

ALTER TABLE patient_receipts
    ADD COLUMN patient_bill_id UUID,
    ADD COLUMN organization_id UUID,
    ADD COLUMN branch_id UUID;

ALTER TABLE patient_refunds
    ADD COLUMN patient_bill_id UUID;

ALTER TABLE patient_refund_receipts
    ADD COLUMN patient_bill_id UUID;

UPDATE patient_receipts r
SET patient_bill_id = b.id,
    organization_id = b.organization_id,
    branch_id = b.branch_id
FROM patient_payments p
JOIN patient_bills b ON b.id = p.patient_bill_id
WHERE p.id = r.patient_payment_id;

UPDATE patient_refunds r
SET patient_bill_id = p.patient_bill_id
FROM patient_payments p
WHERE p.id = r.patient_payment_id;

UPDATE patient_refund_receipts rr
SET patient_bill_id = p.patient_bill_id
FROM patient_refunds r
JOIN patient_payments p ON p.id = r.patient_payment_id
WHERE r.id = rr.patient_refund_id;

ALTER TABLE patient_receipts
    ALTER COLUMN patient_bill_id SET NOT NULL,
    ALTER COLUMN organization_id SET NOT NULL,
    ALTER COLUMN branch_id SET NOT NULL;

ALTER TABLE patient_refund_receipts
    ALTER COLUMN patient_bill_id SET NOT NULL;

CREATE UNIQUE INDEX uq_branches_id_organization
    ON branches (id, organization_id);
CREATE UNIQUE INDEX uq_patients_id_organization
    ON patients (id, organization_id);
CREATE UNIQUE INDEX uq_appointments_scope
    ON appointments (id, organization_id, branch_id, patient_id);
CREATE UNIQUE INDEX uq_patient_bills_id_patient
    ON patient_bills (id, patient_id);
CREATE UNIQUE INDEX uq_patient_bills_id_scope
    ON patient_bills (id, organization_id, branch_id);
CREATE UNIQUE INDEX uq_patient_payments_id_bill
    ON patient_payments (id, patient_bill_id);
CREATE UNIQUE INDEX uq_patient_refunds_id_bill
    ON patient_refunds (id, patient_bill_id);
CREATE UNIQUE INDEX uq_patient_receipts_scope_number
    ON patient_receipts (organization_id, branch_id, receipt_number)
    WHERE receipt_number IS NOT NULL;
CREATE INDEX idx_patient_payments_bill
    ON patient_payments (patient_bill_id);
CREATE INDEX idx_patient_payment_transactions_payment
    ON patient_payment_transactions (patient_payment_id);
CREATE INDEX idx_patient_refunds_payment
    ON patient_refunds (patient_payment_id);

ALTER TABLE patient_bills
    DROP CONSTRAINT fk_patient_bills_appointment,
    ADD CONSTRAINT fk_patient_bills_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_bills_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_bills_branch_organization
        FOREIGN KEY (branch_id, organization_id) REFERENCES branches (id, organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_bills_patient
        FOREIGN KEY (patient_id) REFERENCES patients (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_bills_patient_organization
        FOREIGN KEY (patient_id, organization_id) REFERENCES patients (id, organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_bills_appointment_scope
        FOREIGN KEY (appointment_id, organization_id, branch_id, patient_id)
        REFERENCES appointments (id, organization_id, branch_id, patient_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT ck_patient_bills_appointment_scope
        CHECK (appointment_id IS NULL OR
               (organization_id IS NOT NULL AND branch_id IS NOT NULL AND patient_id IS NOT NULL));

ALTER TABLE patient_payments
    ADD CONSTRAINT fk_patient_payments_bill
        FOREIGN KEY (patient_bill_id) REFERENCES patient_bills (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_payments_bill_patient
        FOREIGN KEY (patient_bill_id, patient_id) REFERENCES patient_bills (id, patient_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;

ALTER TABLE patient_payment_transactions
    ADD CONSTRAINT fk_patient_payment_transactions_payment
        FOREIGN KEY (patient_payment_id) REFERENCES patient_payments (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;

ALTER TABLE patient_refunds
    ADD CONSTRAINT fk_patient_refunds_payment
        FOREIGN KEY (patient_payment_id) REFERENCES patient_payments (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_refunds_bill
        FOREIGN KEY (patient_bill_id) REFERENCES patient_bills (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_refunds_payment_bill
        FOREIGN KEY (patient_payment_id, patient_bill_id)
        REFERENCES patient_payments (id, patient_bill_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT ck_patient_refunds_payment_bill
        CHECK (patient_payment_id IS NULL OR patient_bill_id IS NOT NULL);

ALTER TABLE patient_receipts
    ADD CONSTRAINT fk_patient_receipts_payment
        FOREIGN KEY (patient_payment_id) REFERENCES patient_payments (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_receipts_payment_bill
        FOREIGN KEY (patient_payment_id, patient_bill_id)
        REFERENCES patient_payments (id, patient_bill_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_receipts_bill_scope
        FOREIGN KEY (patient_bill_id, organization_id, branch_id)
        REFERENCES patient_bills (id, organization_id, branch_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;

ALTER TABLE patient_refund_receipts
    DROP CONSTRAINT fk_patient_refund_receipts_refund,
    ADD CONSTRAINT fk_patient_refund_receipts_refund_bill
        FOREIGN KEY (patient_refund_id, patient_bill_id)
        REFERENCES patient_refunds (id, patient_bill_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_refund_receipts_bill_scope
        FOREIGN KEY (patient_bill_id, organization_id, branch_id)
        REFERENCES patient_bills (id, organization_id, branch_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
