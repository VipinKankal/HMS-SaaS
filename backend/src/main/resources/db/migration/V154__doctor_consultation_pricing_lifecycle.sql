CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE service_price_versions
    ADD COLUMN new_effective_to TIMESTAMPTZ,
    ADD COLUMN follow_up_effective_to TIMESTAMPTZ,
    ADD CONSTRAINT chk_spv_doctor_effective_to
        CHECK (follow_up_price IS NULL OR
            ((new_effective_to IS NULL OR new_effective_to > new_effective_from)
             AND (follow_up_effective_to IS NULL OR follow_up_effective_to > follow_up_effective_from)));

ALTER TABLE doctor_fee_operation_rows
    ADD COLUMN new_effective_to TIMESTAMPTZ,
    ADD COLUMN follow_up_effective_to TIMESTAMPTZ,
    ADD CONSTRAINT chk_doctor_fee_operation_effective_to
        CHECK ((new_effective_to IS NULL OR new_effective_to > new_effective_from)
          AND (follow_up_effective_to IS NULL OR follow_up_effective_to > follow_up_effective_from));

ALTER TABLE doctor_fee_operations
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    ADD CONSTRAINT chk_doctor_fee_operation_status CHECK (status IN ('DRAFT', 'PUBLISHED'));

UPDATE doctor_fee_operations
SET status = 'PUBLISHED'
WHERE published_at IS NOT NULL;

CREATE TABLE doctor_fee_effective_periods (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    branch_id UUID REFERENCES branches(id) ON DELETE RESTRICT,
    branch_scope_id UUID NOT NULL,
    doctor_id UUID NOT NULL REFERENCES doctor_profiles(id) ON DELETE RESTRICT,
    price_version_id UUID NOT NULL REFERENCES service_price_versions(id) ON DELETE RESTRICT,
    consultation_type VARCHAR(20) NOT NULL CHECK (consultation_type IN ('NEW', 'FOLLOW_UP')),
    effective_from TIMESTAMPTZ NOT NULL,
    effective_to TIMESTAMPTZ,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PUBLISHED', 'INACTIVE')),
    created_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (effective_to IS NULL OR effective_to > effective_from),
    UNIQUE (price_version_id, consultation_type)
);

WITH type_versions AS (
    SELECT DISTINCT ON (v.organization_id, v.service_id, v.branch_id, x.consultation_type, x.effective_from)
        v.organization_id,
        v.branch_id,
        v.service_id AS doctor_id,
        v.id AS price_version_id,
        x.consultation_type,
        x.effective_from,
        v.created_by,
        v.version_number
    FROM service_price_versions v
    CROSS JOIN LATERAL (
        VALUES ('NEW'::VARCHAR, v.new_effective_from),
               ('FOLLOW_UP'::VARCHAR, v.follow_up_effective_from)
    ) x(consultation_type, effective_from)
    WHERE v.service_kind = 'DOCTOR_FEE'
      AND v.follow_up_price IS NOT NULL
    ORDER BY v.organization_id, v.service_id, v.branch_id, x.consultation_type,
             x.effective_from, v.version_number DESC
), periods AS (
    SELECT type_versions.*,
           lead(effective_from) OVER (
               PARTITION BY organization_id, doctor_id, branch_id, consultation_type
               ORDER BY effective_from
           ) AS effective_to
    FROM type_versions
)
INSERT INTO doctor_fee_effective_periods (
    id, organization_id, branch_id, branch_scope_id, doctor_id, price_version_id,
    consultation_type, effective_from, effective_to, status, created_by
)
SELECT gen_random_uuid(), organization_id, branch_id,
       coalesce(branch_id, '00000000-0000-0000-0000-000000000000'::UUID),
       doctor_id, price_version_id, consultation_type, effective_from, effective_to,
       'PUBLISHED', created_by
FROM periods;

ALTER TABLE doctor_fee_effective_periods
    ADD CONSTRAINT ex_doctor_fee_effective_period_no_overlap
    EXCLUDE USING gist (
        organization_id WITH =,
        doctor_id WITH =,
        branch_scope_id WITH =,
        consultation_type WITH =,
        tstzrange(effective_from, effective_to, '[)') WITH &&
    )
    WHERE (status = 'PUBLISHED');

CREATE INDEX ix_doctor_fee_period_resolution
    ON doctor_fee_effective_periods
       (organization_id, doctor_id, branch_scope_id, consultation_type, effective_from DESC)
    WHERE status = 'PUBLISHED';
