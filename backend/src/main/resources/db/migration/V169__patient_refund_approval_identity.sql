ALTER TABLE patient_refunds
    ADD COLUMN approved_at TIMESTAMPTZ;

CREATE OR REPLACE FUNCTION validate_patient_refund_write()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    consultation_refund BOOLEAN := FALSE;
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.status IS NULL
           OR NEW.status NOT IN ('REQUESTED', 'APPROVED', 'PROCESSED')
           OR NEW.patient_payment_id IS NULL
           OR NEW.patient_bill_id IS NULL
           OR NEW.amount IS NULL
           OR NEW.amount <= 0 THEN
            RAISE EXCEPTION USING ERRCODE = '23503',
                MESSAGE = 'Invalid direct patient refund insert';
        END IF;

        SELECT EXISTS (
            SELECT 1 FROM patient_bills b
            WHERE b.id = NEW.patient_bill_id
              AND b.appointment_id IS NOT NULL
        ) INTO consultation_refund;

        IF NEW.status = 'REQUESTED' THEN
            IF NEW.approved_by IS NOT NULL
               OR NEW.approved_at IS NOT NULL
               OR NEW.execution_method IS NOT NULL
               OR NEW.executed_amount IS NOT NULL
               OR NEW.execution_reference IS NOT NULL
               OR NEW.execution_notes IS NOT NULL
               OR NEW.processed_at IS NOT NULL
               OR NEW.processed_by IS NOT NULL THEN
                RAISE EXCEPTION 'REQUESTED refund cannot contain approval or execution details';
            END IF;
        ELSIF NEW.status = 'APPROVED' THEN
            IF NEW.approved_by IS NULL
               OR NEW.approved_at IS NULL
               OR NEW.execution_method IS NOT NULL
               OR NEW.executed_amount IS NOT NULL
               OR NEW.execution_reference IS NOT NULL
               OR NEW.execution_notes IS NOT NULL
               OR NEW.processed_at IS NOT NULL
               OR NEW.processed_by IS NOT NULL THEN
                RAISE EXCEPTION 'APPROVED refund requires approver identity and timestamp only';
            END IF;
        ELSIF consultation_refund THEN
            IF NEW.approved_by IS NULL
               OR NEW.approved_at IS NULL
               OR NEW.execution_method IS NULL
               OR NEW.execution_method NOT IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER')
               OR NEW.executed_amount IS NULL
               OR NEW.executed_amount <= 0
               OR NEW.executed_amount IS DISTINCT FROM NEW.amount
               OR NEW.processed_at IS NULL
               OR NEW.processed_by IS NULL THEN
                RAISE EXCEPTION 'Consultation PROCESSED refund requires approval and manual execution identity';
            END IF;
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

    SELECT EXISTS (
        SELECT 1 FROM patient_bills b
        WHERE b.id = NEW.patient_bill_id
          AND b.appointment_id IS NOT NULL
    ) INTO consultation_refund;

    IF NEW.status = 'REQUESTED' THEN
        IF NEW.approved_by IS NOT NULL
           OR NEW.approved_at IS NOT NULL
           OR NEW.execution_method IS NOT NULL
           OR NEW.executed_amount IS NOT NULL
           OR NEW.execution_reference IS NOT NULL
           OR NEW.execution_notes IS NOT NULL
           OR NEW.processed_at IS NOT NULL
           OR NEW.processed_by IS NOT NULL THEN
            RAISE EXCEPTION 'REQUESTED refund cannot contain approval or execution details';
        END IF;
    ELSIF NEW.status = 'APPROVED' THEN
        IF NEW.approved_by IS NULL
           OR NEW.approved_at IS NULL
           OR NEW.execution_method IS NOT NULL
           OR NEW.executed_amount IS NOT NULL
           OR NEW.execution_reference IS NOT NULL
           OR NEW.execution_notes IS NOT NULL
           OR NEW.processed_at IS NOT NULL
           OR NEW.processed_by IS NOT NULL THEN
            RAISE EXCEPTION 'APPROVED refund requires approver identity and timestamp only';
        END IF;
    ELSIF NEW.status = 'PROCESSED' AND consultation_refund THEN
        IF NEW.approved_by IS NULL
           OR NEW.approved_at IS NULL
           OR NEW.execution_method IS NULL
           OR NEW.execution_method NOT IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER')
           OR NEW.executed_amount IS NULL
           OR NEW.executed_amount <= 0
           OR NEW.executed_amount IS DISTINCT FROM NEW.amount
           OR NEW.processed_at IS NULL
           OR NEW.processed_by IS NULL THEN
            RAISE EXCEPTION 'Consultation PROCESSED refund requires approval and manual execution identity';
        END IF;
    ELSIF NEW.status IS NULL OR NEW.status NOT IN ('PROCESSED') THEN
        RAISE EXCEPTION 'Invalid patient refund status';
    END IF;

    IF OLD.status = 'REQUESTED' AND NEW.status = 'APPROVED' THEN
        NULL;
    ELSIF OLD.status = 'APPROVED' AND NEW.status = 'PROCESSED' THEN
        IF NEW.approved_by IS DISTINCT FROM OLD.approved_by
           OR NEW.approved_at IS DISTINCT FROM OLD.approved_at THEN
            RAISE EXCEPTION 'Approval identity and timestamp are immutable';
        END IF;
    ELSIF NEW.status IS DISTINCT FROM OLD.status THEN
        RAISE EXCEPTION 'Invalid patient refund status transition';
    ELSIF NEW.approved_by IS DISTINCT FROM OLD.approved_by
       OR NEW.approved_at IS DISTINCT FROM OLD.approved_at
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
