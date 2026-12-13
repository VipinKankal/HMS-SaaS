ALTER TABLE patient_payment_collections
    ADD COLUMN collected_by_name VARCHAR(200);

UPDATE patient_payment_collections c
SET collected_by_name = coalesce(
        nullif(trim(concat_ws(' ',
            nullif(trim(u.first_name), ''),
            nullif(trim(u.middle_name), ''),
            nullif(trim(u.last_name), ''))), ''),
        u.email)
FROM users u
WHERE u.id = c.collected_by;

CREATE OR REPLACE FUNCTION prevent_patient_payment_collection_identity_change()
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
       OR NEW.collection_type IS DISTINCT FROM OLD.collection_type
       OR NEW.collected_by IS DISTINCT FROM OLD.collected_by
       OR NEW.collected_by_name IS DISTINCT FROM OLD.collected_by_name
       OR NEW.collected_at IS DISTINCT FROM OLD.collected_at
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'Patient payment collection identity and scope are immutable; attribution is immutable';
    END IF;
    RETURN NEW;
END;
$$;
