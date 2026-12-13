DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM patient_payments p
        JOIN patient_refunds r ON r.patient_payment_id = p.id
        WHERE r.status IN ('APPROVED', 'PROCESSED')
        GROUP BY p.id, p.amount, p.status
        HAVING p.status NOT IN ('SUCCESS', 'COMPLETED')
            OR p.amount IS NULL
            OR count(*) FILTER (WHERE r.amount IS NULL OR r.amount <= 0) > 0
            OR sum(r.amount) > p.amount
    ) OR EXISTS (
        SELECT 1
        FROM patient_refunds r
        LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
        WHERE r.status IN ('APPROVED', 'PROCESSED')
          AND (p.id IS NULL OR r.amount IS NULL OR r.amount <= 0)
    ) THEN
        RAISE EXCEPTION
            'V167 preflight failed: committed refunds are invalid or exceed a successful payment';
    END IF;

    IF EXISTS (
        SELECT patient_payment_id
        FROM patient_receipts
        WHERE patient_payment_id IS NOT NULL
        GROUP BY patient_payment_id
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION
            'V167 preflight failed: multiple original receipts exist for one payment';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM patient_refund_receipts rr
        JOIN patient_refunds r ON r.id = rr.patient_refund_id
        WHERE r.status IS DISTINCT FROM 'PROCESSED'
    ) THEN
        RAISE EXCEPTION
            'V167 preflight failed: a refund receipt is linked to a refund that is not processed';
    END IF;
END $$;

ALTER TABLE patient_refunds
    ADD COLUMN execution_method VARCHAR(24),
    ADD COLUMN executed_amount NUMERIC(19,4),
    ADD COLUMN execution_reference VARCHAR(255),
    ADD COLUMN execution_notes VARCHAR(500),
    ADD COLUMN processed_by UUID,
    ADD CONSTRAINT ck_patient_refunds_execution_method
        CHECK (execution_method IS NULL OR
               execution_method IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER')),
    ADD CONSTRAINT ck_patient_refunds_executed_amount
        CHECK (executed_amount IS NULL OR
               (executed_amount > 0 AND executed_amount = amount)),
    ADD CONSTRAINT ck_patient_refunds_execution_reference_length
        CHECK (execution_reference IS NULL OR char_length(execution_reference) <= 255),
    ADD CONSTRAINT ck_patient_refunds_execution_notes_length
        CHECK (execution_notes IS NULL OR char_length(execution_notes) <= 500);

CREATE TABLE patient_payment_refund_balances (
    patient_payment_id UUID NOT NULL,
    committed_amount NUMERIC(19,4) NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_patient_payment_refund_balances PRIMARY KEY (patient_payment_id),
    CONSTRAINT ck_patient_payment_refund_balances_amount CHECK (committed_amount >= 0),
    CONSTRAINT fk_patient_payment_refund_balances_payment
        FOREIGN KEY (patient_payment_id) REFERENCES patient_payments (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE
);

INSERT INTO patient_payment_refund_balances (patient_payment_id, committed_amount)
SELECT p.id,
       coalesce(sum(r.amount) FILTER (WHERE r.status IN ('APPROVED', 'PROCESSED')), 0)
FROM patient_payments p
LEFT JOIN patient_refunds r ON r.patient_payment_id = p.id
GROUP BY p.id;

CREATE UNIQUE INDEX uq_patient_receipts_payment
    ON patient_receipts (patient_payment_id)
    WHERE patient_payment_id IS NOT NULL;

CREATE FUNCTION apply_patient_payment_refund_delta(payment_id UUID, delta NUMERIC)
RETURNS VOID
LANGUAGE plpgsql
AS $$
DECLARE
    payment_amount NUMERIC(19,4);
    payment_status VARCHAR(40);
    affected_rows INTEGER;
BEGIN
    IF delta = 0 THEN
        RETURN;
    END IF;

    SELECT p.amount, p.status
    INTO payment_amount, payment_status
    FROM patient_payments p
    WHERE p.id = payment_id
    FOR UPDATE;

    IF NOT FOUND
       OR payment_status NOT IN ('SUCCESS', 'COMPLETED')
       OR payment_amount IS NULL
       OR payment_amount <= 0 THEN
        RAISE EXCEPTION 'Refund balance requires a successful payment with a positive amount';
    END IF;

    INSERT INTO patient_payment_refund_balances (patient_payment_id, committed_amount)
    VALUES (payment_id, 0)
    ON CONFLICT (patient_payment_id) DO NOTHING;

    UPDATE patient_payment_refund_balances
    SET committed_amount = committed_amount + delta,
        updated_at = CURRENT_TIMESTAMP
    WHERE patient_payment_id = payment_id
      AND committed_amount + delta >= 0
      AND committed_amount + delta <= payment_amount;

    GET DIAGNOSTICS affected_rows = ROW_COUNT;
    IF affected_rows <> 1 THEN
        RAISE EXCEPTION 'Cumulative approved and processed refunds cannot exceed the payment amount';
    END IF;
END;
$$;

CREATE FUNCTION maintain_patient_payment_refund_balance()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    was_committed BOOLEAN := FALSE;
    is_committed BOOLEAN := FALSE;
    refund_delta NUMERIC(19,4) := 0;
BEGIN
    IF TG_OP = 'UPDATE' THEN
        was_committed := OLD.status IN ('APPROVED', 'PROCESSED');
        is_committed := NEW.status IN ('APPROVED', 'PROCESSED');
        IF was_committed AND NOT is_committed THEN
            refund_delta := -OLD.amount;
        ELSIF NOT was_committed AND is_committed THEN
            refund_delta := NEW.amount;
        END IF;
    ELSE
        is_committed := NEW.status IN ('APPROVED', 'PROCESSED');
        IF is_committed THEN
            refund_delta := NEW.amount;
        END IF;
    END IF;

    IF refund_delta <> 0 THEN
        PERFORM apply_patient_payment_refund_delta(NEW.patient_payment_id, refund_delta);
    END IF;
    RETURN NEW;
END;
$$;

CREATE FUNCTION validate_patient_refund_write()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.status NOT IN ('REQUESTED', 'APPROVED', 'PROCESSED')
           OR NEW.patient_payment_id IS NULL
           OR NEW.patient_bill_id IS NULL
           OR NEW.amount IS NULL
           OR NEW.amount <= 0 THEN
            RAISE EXCEPTION USING ERRCODE = '23503',
                MESSAGE = 'New refunds must contain a valid payment, bill, amount, and lifecycle status';
        END IF;
        RETURN NEW;
    END IF;

    IF NEW.id IS DISTINCT FROM OLD.id
       OR NEW.patient_payment_id IS DISTINCT FROM OLD.patient_payment_id
       OR NEW.patient_bill_id IS DISTINCT FROM OLD.patient_bill_id
       OR NEW.refund_method_id IS DISTINCT FROM OLD.refund_method_id
       OR NEW.amount IS DISTINCT FROM OLD.amount
       OR NEW.reason IS DISTINCT FROM OLD.reason
       OR NEW.requested_by IS DISTINCT FROM OLD.requested_by
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'Refund request and financial identity fields are immutable';
    END IF;

    IF OLD.status = 'REQUESTED' AND NEW.status = 'APPROVED' THEN
        IF NEW.approved_by IS NULL
           OR NEW.execution_method IS NOT NULL
           OR NEW.executed_amount IS NOT NULL
           OR NEW.execution_reference IS NOT NULL
           OR NEW.execution_notes IS NOT NULL
           OR NEW.processed_at IS NOT NULL
           OR NEW.processed_by IS NOT NULL THEN
            RAISE EXCEPTION 'Approval must not include manual execution details';
        END IF;
    ELSIF OLD.status = 'APPROVED' AND NEW.status = 'PROCESSED' THEN
        IF NEW.approved_by IS DISTINCT FROM OLD.approved_by
           OR NEW.execution_method NOT IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER')
           OR NEW.executed_amount IS NULL
           OR NEW.executed_amount <= 0
           OR NEW.executed_amount IS DISTINCT FROM NEW.amount
           OR NEW.processed_at IS NULL
           OR NEW.processed_by IS NULL THEN
            RAISE EXCEPTION 'Processing requires matching amount, method, execution time, and staff identity';
        END IF;
    ELSIF NEW.status IS DISTINCT FROM OLD.status THEN
        RAISE EXCEPTION 'Invalid patient refund status transition';
    ELSIF NEW.approved_by IS DISTINCT FROM OLD.approved_by
       OR NEW.execution_method IS DISTINCT FROM OLD.execution_method
       OR NEW.executed_amount IS DISTINCT FROM OLD.executed_amount
       OR NEW.execution_reference IS DISTINCT FROM OLD.execution_reference
       OR NEW.execution_notes IS DISTINCT FROM OLD.execution_notes
       OR NEW.processed_at IS DISTINCT FROM OLD.processed_at
       OR NEW.processed_by IS DISTINCT FROM OLD.processed_by THEN
        RAISE EXCEPTION 'Refund approval and execution history is immutable';
    END IF;
    RETURN NEW;
END;
$$;

CREATE FUNCTION prevent_patient_refund_delete()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Patient refund financial records cannot be deleted';
END;
$$;

CREATE TRIGGER trg_validate_patient_refund_write
BEFORE INSERT OR UPDATE ON patient_refunds
FOR EACH ROW EXECUTE FUNCTION validate_patient_refund_write();

CREATE TRIGGER trg_maintain_patient_payment_refund_balance
AFTER INSERT OR UPDATE ON patient_refunds
FOR EACH ROW EXECUTE FUNCTION maintain_patient_payment_refund_balance();

CREATE TRIGGER trg_prevent_patient_refund_delete
BEFORE DELETE ON patient_refunds
FOR EACH ROW EXECUTE FUNCTION prevent_patient_refund_delete();

CREATE FUNCTION create_patient_payment_refund_balance()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO patient_payment_refund_balances (patient_payment_id, committed_amount)
    VALUES (NEW.id, 0)
    ON CONFLICT (patient_payment_id) DO NOTHING;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_create_patient_payment_refund_balance
AFTER INSERT ON patient_payments
FOR EACH ROW EXECUTE FUNCTION create_patient_payment_refund_balance();

CREATE FUNCTION prevent_successful_patient_payment_mutation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF OLD.status IN ('SUCCESS', 'COMPLETED') THEN
        IF TG_OP = 'DELETE' THEN
            RAISE EXCEPTION USING ERRCODE = '23503',
                MESSAGE = 'Successful patient payments cannot be deleted';
        END IF;
        IF NEW.patient_bill_id IS DISTINCT FROM OLD.patient_bill_id
           OR NEW.patient_id IS DISTINCT FROM OLD.patient_id
           OR NEW.payment_method_id IS DISTINCT FROM OLD.payment_method_id
           OR NEW.amount IS DISTINCT FROM OLD.amount
           OR NEW.currency_code IS DISTINCT FROM OLD.currency_code
           OR NEW.status IS DISTINCT FROM OLD.status
           OR NEW.paid_at IS DISTINCT FROM OLD.paid_at
           OR NEW.reference_number IS DISTINCT FROM OLD.reference_number
           OR NEW.mixed_collection_id IS DISTINCT FROM OLD.mixed_collection_id
           OR NEW.patient_payment_collection_id IS DISTINCT FROM OLD.patient_payment_collection_id THEN
            IF NEW.patient_id IS DISTINCT FROM OLD.patient_id THEN
                RAISE EXCEPTION 'Patient payment collection contains a tender for a different patient';
            END IF;
            RAISE EXCEPTION 'Successful patient payment financial details are immutable';
        END IF;
    END IF;
    RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END;
$$;

CREATE TRIGGER trg_prevent_successful_patient_payment_mutation
BEFORE UPDATE OR DELETE ON patient_payments
FOR EACH ROW EXECUTE FUNCTION prevent_successful_patient_payment_mutation();

CREATE FUNCTION prevent_patient_receipt_mutation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Original patient receipts are immutable';
END;
$$;

CREATE TRIGGER trg_prevent_patient_receipt_mutation
BEFORE UPDATE OR DELETE ON patient_receipts
FOR EACH ROW EXECUTE FUNCTION prevent_patient_receipt_mutation();

CREATE FUNCTION require_processed_patient_refund_receipt()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM patient_refunds r
        WHERE r.id = NEW.patient_refund_id
          AND r.status = 'PROCESSED'
    ) THEN
        RAISE EXCEPTION 'A refund receipt can only be issued for a processed refund';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_require_processed_patient_refund_receipt
BEFORE INSERT ON patient_refund_receipts
FOR EACH ROW EXECUTE FUNCTION require_processed_patient_refund_receipt();

CREATE TRIGGER trg_prevent_patient_refund_receipt_mutation
BEFORE UPDATE OR DELETE ON patient_refund_receipts
FOR EACH ROW EXECUTE FUNCTION prevent_patient_receipt_mutation();
