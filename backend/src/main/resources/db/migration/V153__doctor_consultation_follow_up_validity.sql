ALTER TABLE service_price_versions
    ADD COLUMN follow_up_validity_days INTEGER,
    ADD COLUMN new_effective_from TIMESTAMPTZ,
    ADD COLUMN follow_up_effective_from TIMESTAMPTZ;

ALTER TABLE service_price_versions DISABLE TRIGGER immutable_paired_doctor_price;

UPDATE service_price_versions
SET follow_up_validity_days = 7
WHERE service_kind = 'DOCTOR_FEE'
  AND follow_up_price IS NOT NULL;

UPDATE service_price_versions
SET new_effective_from = effective_from,
    follow_up_effective_from = effective_from
WHERE service_kind = 'DOCTOR_FEE'
  AND follow_up_price IS NOT NULL;

ALTER TABLE service_price_versions ENABLE TRIGGER immutable_paired_doctor_price;

ALTER TABLE service_price_versions
    ADD CONSTRAINT chk_spv_doctor_follow_up_validity
        CHECK (follow_up_price IS NULL OR follow_up_validity_days BETWEEN 0 AND 3650),
    ADD CONSTRAINT chk_spv_doctor_consultation_effective_dates
        CHECK (follow_up_price IS NULL OR
            (new_effective_from IS NOT NULL AND follow_up_effective_from IS NOT NULL));

ALTER TABLE doctor_fee_operation_rows
    ADD COLUMN follow_up_validity_days INTEGER NOT NULL DEFAULT 7,
    ADD COLUMN new_effective_from TIMESTAMPTZ,
    ADD COLUMN follow_up_effective_from TIMESTAMPTZ
        DEFAULT TIMESTAMPTZ '1970-01-01 00:00:00+00'
        CHECK (follow_up_validity_days BETWEEN 0 AND 3650);

UPDATE doctor_fee_operation_rows
SET new_effective_from = effective_from
WHERE new_effective_from IS NULL;

UPDATE doctor_fee_operation_rows
SET follow_up_effective_from = effective_from
WHERE follow_up_effective_from = TIMESTAMPTZ '1970-01-01 00:00:00+00';

ALTER TABLE doctor_fee_operation_rows
    ALTER COLUMN new_effective_from SET NOT NULL,
    ALTER COLUMN follow_up_effective_from SET NOT NULL,
    ALTER COLUMN follow_up_effective_from DROP DEFAULT;

ALTER TABLE appointments
    ADD COLUMN follow_up_validity_days_snapshot INTEGER,
    ADD COLUMN follow_up_eligible_until DATE;

ALTER TABLE consultations
    ADD COLUMN applied_follow_up_validity_days INTEGER,
    ADD COLUMN follow_up_eligible_until DATE;

UPDATE appointments a
SET follow_up_validity_days_snapshot = 7
WHERE a.consultation_fee_type IS NOT NULL
  AND a.follow_up_validity_days_snapshot IS NULL;

UPDATE consultations c
SET applied_follow_up_validity_days = COALESCE(a.follow_up_validity_days_snapshot, 7),
    follow_up_eligible_until =
        (c.completed_at AT TIME ZONE 'Asia/Kolkata')::DATE
        + COALESCE(a.follow_up_validity_days_snapshot, 7)
FROM opd_visits v
LEFT JOIN appointments a ON a.id = v.appointment_id
WHERE c.opd_visit_id = v.id
  AND c.status = 'COMPLETED'
  AND c.completed_at IS NOT NULL;

ALTER TABLE appointments
    ADD CONSTRAINT chk_appointment_follow_up_validity_snapshot
        CHECK (follow_up_validity_days_snapshot IS NULL
            OR follow_up_validity_days_snapshot BETWEEN 0 AND 3650);

ALTER TABLE consultations
    ADD CONSTRAINT chk_consultation_follow_up_validity_snapshot
        CHECK (applied_follow_up_validity_days IS NULL
            OR applied_follow_up_validity_days BETWEEN 0 AND 3650);

ALTER TABLE appointments
    ADD CONSTRAINT fk_appointment_consultation_fee_version
        FOREIGN KEY (consultation_fee_version_id)
        REFERENCES service_price_versions(id)
        ON DELETE RESTRICT;

CREATE INDEX ix_consultation_follow_up_scope
    ON consultations(opd_visit_id, completed_at DESC)
    WHERE status = 'COMPLETED' AND follow_up_eligible_until IS NOT NULL;

DROP INDEX IF EXISTS uq_spv_paired_date;

CREATE INDEX ix_spv_doctor_new_effective
    ON service_price_versions(organization_id, service_id, branch_id, new_effective_from DESC)
    WHERE follow_up_price IS NOT NULL;

CREATE INDEX ix_spv_doctor_follow_up_effective
    ON service_price_versions(organization_id, service_id, branch_id, follow_up_effective_from DESC)
    WHERE follow_up_price IS NOT NULL;
