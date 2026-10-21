-- Owner-managed, immutable, effective-dated service price versions (FLOW-08 Service
-- & Pricing Management). A price change always inserts a new row; existing rows are
-- never price-updated. Rows transition only through status (SCHEDULED/ACTIVE ->
-- SUPERSEDED/CANCELLED) and effective_to. The live catalog price columns
-- (lab_test_masters.price, radiology_procedures.price, doctor_fees.fee) are
-- write-through projections of the current ACTIVE version.
CREATE TABLE service_price_versions (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NULL,
    service_kind VARCHAR(30) NOT NULL,
    service_id UUID NOT NULL,
    appointment_type_id UUID NULL,
    previous_price NUMERIC(19, 4) NULL,
    price NUMERIC(19, 4) NOT NULL,
    currency_code CHAR(3) NULL,
    effective_from TIMESTAMPTZ NOT NULL,
    effective_to TIMESTAMPTZ NULL,
    status VARCHAR(30) NOT NULL,
    change_reason VARCHAR(500) NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_spv_status CHECK (status IN ('SCHEDULED', 'ACTIVE', 'SUPERSEDED', 'CANCELLED')),
    CONSTRAINT chk_spv_price_non_negative CHECK (price >= 0),
    CONSTRAINT chk_spv_kind CHECK (service_kind IN ('DOCTOR_FEE', 'LAB_TEST', 'RADIOLOGY_PROCEDURE'))
);

CREATE INDEX ix_spv_org_kind ON service_price_versions (organization_id, service_kind);
CREATE INDEX ix_spv_service_kind_status ON service_price_versions (service_kind, service_id, status);
CREATE INDEX ix_spv_effective_from ON service_price_versions (effective_from);

-- At most one ACTIVE version per (kind, service, appointment type, branch) scope.
CREATE UNIQUE INDEX uq_spv_one_active_scope ON service_price_versions (
    service_kind,
    service_id,
    COALESCE(appointment_type_id, '00000000-0000-0000-0000-000000000000'::uuid),
    COALESCE(branch_id, '00000000-0000-0000-0000-000000000000'::uuid)
) WHERE status = 'ACTIVE';
