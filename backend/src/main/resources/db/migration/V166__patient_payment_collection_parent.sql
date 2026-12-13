DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM patient_payments p
        LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE p.patient_bill_id IS NULL
           OR b.id IS NULL
           OR b.organization_id IS NULL
           OR b.branch_id IS NULL
           OR p.currency_code IS NULL
           OR char_length(btrim(p.currency_code)) <> 3
           OR (p.status IN ('SUCCESS', 'COMPLETED')
               AND (p.amount IS NULL OR p.amount <= 0))
    ) THEN
        RAISE EXCEPTION
            'V166 preflight failed: a payment lacks a valid bill, tenant scope, currency, or successful amount';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM patient_payments p
        LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
        WHERE p.mixed_collection_id IS NOT NULL
        GROUP BY p.mixed_collection_id
        HAVING count(DISTINCT p.patient_bill_id) > 1
            OR count(DISTINCT b.organization_id) > 1
            OR count(DISTINCT b.branch_id) > 1
            OR count(DISTINCT p.currency_code) > 1
            OR count(*) FILTER (
                WHERE p.patient_bill_id IS NULL
                   OR b.id IS NULL
                   OR b.organization_id IS NULL
                   OR b.branch_id IS NULL
                   OR p.currency_code IS NULL
            ) > 0
    ) THEN
        RAISE EXCEPTION
            'V166 preflight failed: a legacy mixed collection spans bills, tenants, branches, or currencies';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM patient_payments single_payment
        WHERE single_payment.mixed_collection_id IS NULL
          AND EXISTS (
              SELECT 1
              FROM patient_payments mixed_payment
              WHERE mixed_payment.mixed_collection_id = single_payment.id
          )
    ) THEN
        RAISE EXCEPTION
            'V166 preflight failed: a legacy collection identity collides with a single payment ID';
    END IF;
END $$;

CREATE TABLE patient_payment_collections (
    id UUID NOT NULL,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    patient_bill_id UUID NOT NULL,
    patient_id UUID,
    currency_code CHAR(3) NOT NULL,
    collection_type VARCHAR(16) NOT NULL,
    total_amount NUMERIC(19,4) NOT NULL,
    collected_at TIMESTAMPTZ NOT NULL,
    collected_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_patient_payment_collections PRIMARY KEY (id),
    CONSTRAINT ck_patient_payment_collections_type
        CHECK (collection_type IN ('SINGLE', 'MIXED')),
    CONSTRAINT ck_patient_payment_collections_total
        CHECK (total_amount >= 0),
    CONSTRAINT ck_patient_payment_collections_currency
        CHECK (char_length(btrim(currency_code)) = 3),
    CONSTRAINT uq_patient_payment_collections_id_bill_currency
        UNIQUE (id, patient_bill_id, currency_code),
    CONSTRAINT uq_patient_payment_collections_id_bill_patient_currency
        UNIQUE (id, patient_bill_id, patient_id, currency_code),
    CONSTRAINT uq_patient_payment_collections_scope
        UNIQUE (id, organization_id, branch_id, patient_bill_id, currency_code),
    CONSTRAINT fk_patient_payment_collections_bill_scope
        FOREIGN KEY (patient_bill_id, organization_id, branch_id)
        REFERENCES patient_bills (id, organization_id, branch_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_patient_payment_collections_bill_patient
        FOREIGN KEY (patient_bill_id, patient_id)
        REFERENCES patient_bills (id, patient_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE
);

ALTER TABLE patient_payments
    ADD COLUMN patient_payment_collection_id UUID;

INSERT INTO patient_payment_collections (
    id, organization_id, branch_id, patient_bill_id, patient_id, currency_code,
    collection_type, total_amount, collected_at, collected_by, created_at
)
SELECT DISTINCT ON (p.mixed_collection_id)
       p.mixed_collection_id,
       b.organization_id,
       b.branch_id,
       b.id,
       b.patient_id,
       p.currency_code,
       'MIXED',
       sum(CASE WHEN p.status IN ('SUCCESS', 'COMPLETED') THEN p.amount ELSE 0 END)
           OVER (PARTITION BY p.mixed_collection_id),
       coalesce(
           min(coalesce(p.paid_at, p.created_at)) OVER (PARTITION BY p.mixed_collection_id),
           current_timestamp),
       actor.user_id,
       coalesce(
           min(p.created_at) OVER (PARTITION BY p.mixed_collection_id),
           current_timestamp)
FROM patient_payments p
JOIN patient_bills b ON b.id = p.patient_bill_id
LEFT JOIN LATERAL (
    SELECT al.user_id
    FROM audit_logs al
    WHERE al.entity_type = 'PatientPayment'
      AND al.entity_id = p.id
      AND al.action = 'PATIENT_PAYMENT_CREATE'
    ORDER BY al.created_at, al.id
    LIMIT 1
) actor ON true
WHERE p.mixed_collection_id IS NOT NULL
ORDER BY p.mixed_collection_id, p.id;

INSERT INTO patient_payment_collections (
    id, organization_id, branch_id, patient_bill_id, patient_id, currency_code,
    collection_type, total_amount, collected_at, collected_by, created_at
)
SELECT p.id,
       b.organization_id,
       b.branch_id,
       b.id,
       b.patient_id,
       p.currency_code,
       'SINGLE',
       CASE WHEN p.status IN ('SUCCESS', 'COMPLETED') THEN p.amount ELSE 0 END,
       coalesce(p.paid_at, p.created_at, current_timestamp),
       actor.user_id,
       coalesce(p.created_at, current_timestamp)
FROM patient_payments p
JOIN patient_bills b ON b.id = p.patient_bill_id
LEFT JOIN LATERAL (
    SELECT al.user_id
    FROM audit_logs al
    WHERE al.entity_type = 'PatientPayment'
      AND al.entity_id = p.id
      AND al.action = 'PATIENT_PAYMENT_CREATE'
    ORDER BY al.created_at, al.id
    LIMIT 1
) actor ON true
WHERE p.mixed_collection_id IS NULL;

UPDATE patient_payments
SET patient_payment_collection_id = coalesce(mixed_collection_id, id);

ALTER TABLE patient_payments
    ALTER COLUMN patient_bill_id SET NOT NULL,
    ALTER COLUMN currency_code SET NOT NULL,
    ALTER COLUMN patient_payment_collection_id SET NOT NULL,
    ADD CONSTRAINT ck_patient_payments_collection_legacy_id
        CHECK (mixed_collection_id IS NULL OR mixed_collection_id = patient_payment_collection_id),
    ADD CONSTRAINT ck_patient_payments_successful_amount
        CHECK (status NOT IN ('SUCCESS', 'COMPLETED') OR (amount IS NOT NULL AND amount > 0)),
    ADD CONSTRAINT fk_patient_payments_collection_bill_currency
        FOREIGN KEY (patient_payment_collection_id, patient_bill_id, currency_code)
        REFERENCES patient_payment_collections (id, patient_bill_id, currency_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patient_payments_collection_bill_patient_currency
        FOREIGN KEY (patient_payment_collection_id, patient_bill_id, patient_id, currency_code)
        REFERENCES patient_payment_collections (id, patient_bill_id, patient_id, currency_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;

CREATE INDEX idx_patient_payment_collections_scope_collected
    ON patient_payment_collections (organization_id, branch_id, collected_at DESC);
CREATE INDEX idx_patient_payments_collection
    ON patient_payments (patient_payment_collection_id);

CREATE FUNCTION assert_patient_payment_collection_state(collection_id UUID)
RETURNS VOID
LANGUAGE plpgsql
AS $$
DECLARE
    collection_total NUMERIC(19,4);
    successful_total NUMERIC(19,4);
    collection_type_value VARCHAR(16);
    tender_count BIGINT;
BEGIN
    IF collection_id IS NULL THEN
        RETURN;
    END IF;

    SELECT c.total_amount,
           c.collection_type,
           coalesce(sum(p.amount) FILTER (WHERE p.status IN ('SUCCESS', 'COMPLETED')), 0),
           count(p.id)
    INTO collection_total, collection_type_value, successful_total, tender_count
    FROM patient_payment_collections c
    LEFT JOIN patient_payments p ON p.patient_payment_collection_id = c.id
    WHERE c.id = collection_id
    GROUP BY c.id;

    IF NOT FOUND THEN
        RETURN;
    END IF;

    IF collection_total IS DISTINCT FROM successful_total THEN
        RAISE EXCEPTION
            'Patient payment collection % total does not equal its successful tenders',
            collection_id;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM patient_payments p
        JOIN patient_payment_collections c ON c.id = p.patient_payment_collection_id
        WHERE p.patient_payment_collection_id = collection_id
          AND p.patient_id IS DISTINCT FROM c.patient_id
    ) THEN
        RAISE EXCEPTION
            'Patient payment collection % contains a tender for a different patient',
            collection_id;
    END IF;

    IF collection_type_value = 'SINGLE' AND tender_count <> 1 THEN
        RAISE EXCEPTION
            'Single patient payment collection % must contain exactly one tender',
            collection_id;
    END IF;

    IF collection_type_value = 'MIXED' AND (
        tender_count = 0
        OR EXISTS (
            SELECT 1
            FROM patient_payments p
            WHERE p.patient_payment_collection_id = collection_id
              AND p.mixed_collection_id IS DISTINCT FROM collection_id
        )
    ) THEN
        RAISE EXCEPTION
            'Mixed patient payment collection % contains an invalid tender identity',
            collection_id;
    END IF;
END;
$$;

CREATE FUNCTION validate_patient_payment_collection_change()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_TABLE_NAME = 'patient_payments' THEN
        IF TG_OP <> 'INSERT' THEN
            PERFORM assert_patient_payment_collection_state(OLD.patient_payment_collection_id);
        END IF;
        IF TG_OP <> 'DELETE' THEN
            PERFORM assert_patient_payment_collection_state(NEW.patient_payment_collection_id);
        END IF;
    ELSE
        PERFORM assert_patient_payment_collection_state(NEW.id);
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER trg_patient_payment_collection_parent_total
AFTER INSERT OR UPDATE ON patient_payment_collections
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION validate_patient_payment_collection_change();

CREATE CONSTRAINT TRIGGER trg_patient_payment_collection_tender_total
AFTER INSERT OR UPDATE OR DELETE ON patient_payments
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION validate_patient_payment_collection_change();

CREATE FUNCTION prevent_patient_payment_collection_identity_change()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.id IS DISTINCT FROM OLD.id
       OR NEW.organization_id IS DISTINCT FROM OLD.organization_id
       OR NEW.branch_id IS DISTINCT FROM OLD.branch_id
       OR NEW.patient_bill_id IS DISTINCT FROM OLD.patient_bill_id
       OR NEW.patient_id IS DISTINCT FROM OLD.patient_id
       OR NEW.currency_code IS DISTINCT FROM OLD.currency_code
       OR NEW.collection_type IS DISTINCT FROM OLD.collection_type THEN
        RAISE EXCEPTION 'Patient payment collection identity and scope are immutable';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_patient_payment_collection_identity_immutable
BEFORE UPDATE ON patient_payment_collections
FOR EACH ROW EXECUTE FUNCTION prevent_patient_payment_collection_identity_change();
