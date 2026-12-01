ALTER TABLE discharge_clearance_history
    DROP CONSTRAINT IF EXISTS discharge_clearance_history_status_check;

ALTER TABLE discharge_clearance_history
    ADD CONSTRAINT discharge_clearance_history_status_check
    CHECK (status IN ('PENDING', 'CLEARED', 'APPROVED', 'REJECTED'));

CREATE TABLE ipd_covering_doctor_authorizations (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE RESTRICT,
    admission_id UUID NOT NULL REFERENCES admissions(id) ON DELETE RESTRICT,
    doctor_profile_id UUID NOT NULL REFERENCES doctor_profiles(id) ON DELETE RESTRICT,
    authorized_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    authorized_at TIMESTAMPTZ NOT NULL,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    revoked_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    revocation_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_ipd_covering_doctor_authorization_period CHECK (valid_until > valid_from),
    CONSTRAINT ck_ipd_covering_doctor_revocation
        CHECK ((revoked_at IS NULL AND revoked_by_user_id IS NULL AND revocation_reason IS NULL)
            OR (revoked_at IS NOT NULL AND revoked_by_user_id IS NOT NULL
                AND NULLIF(BTRIM(revocation_reason), '') IS NOT NULL))
);

CREATE INDEX ix_ipd_covering_doctor_authorization_scope
    ON ipd_covering_doctor_authorizations
        (organization_id, branch_id, admission_id, doctor_profile_id, valid_from, valid_until);

CREATE TABLE ipd_covering_doctor_authorization_history (
    id UUID PRIMARY KEY,
    authorization_id UUID NOT NULL
        REFERENCES ipd_covering_doctor_authorizations(id) ON DELETE RESTRICT,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE RESTRICT,
    admission_id UUID NOT NULL REFERENCES admissions(id) ON DELETE RESTRICT,
    doctor_profile_id UUID NOT NULL REFERENCES doctor_profiles(id) ON DELETE RESTRICT,
    event_type VARCHAR(30) NOT NULL CHECK (event_type IN ('AUTHORIZED', 'REVOKED')),
    actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ NOT NULL,
    reason TEXT,
    recorded_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_ipd_covering_doctor_authorization_history
    ON ipd_covering_doctor_authorization_history
        (organization_id, branch_id, admission_id, recorded_at);

CREATE TRIGGER immutable_ipd_covering_doctor_authorization_history
    BEFORE UPDATE OR DELETE ON ipd_covering_doctor_authorization_history
    FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();

CREATE FUNCTION ipd_guard_covering_doctor_authorization_update()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF OLD.revoked_at IS NOT NULL
       OR NEW.id IS DISTINCT FROM OLD.id
       OR NEW.organization_id IS DISTINCT FROM OLD.organization_id
       OR NEW.branch_id IS DISTINCT FROM OLD.branch_id
       OR NEW.admission_id IS DISTINCT FROM OLD.admission_id
       OR NEW.doctor_profile_id IS DISTINCT FROM OLD.doctor_profile_id
       OR NEW.authorized_by_user_id IS DISTINCT FROM OLD.authorized_by_user_id
       OR NEW.authorized_at IS DISTINCT FROM OLD.authorized_at
       OR NEW.valid_from IS DISTINCT FROM OLD.valid_from
       OR NEW.valid_until IS DISTINCT FROM OLD.valid_until
       OR NEW.created_at IS DISTINCT FROM OLD.created_at
       OR (NEW.revoked_at IS NULL AND OLD.revoked_at IS NULL)
       OR NEW.updated_at < OLD.updated_at THEN
        RAISE EXCEPTION 'Covering doctor authorization history is immutable except for one-time revocation';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER guard_ipd_covering_doctor_authorization_update
    BEFORE UPDATE ON ipd_covering_doctor_authorizations
    FOR EACH ROW EXECUTE FUNCTION ipd_guard_covering_doctor_authorization_update();

CREATE TABLE ipd_medical_clearance_decisions (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE RESTRICT,
    admission_id UUID NOT NULL REFERENCES admissions(id) ON DELETE RESTRICT,
    clearance_id UUID NOT NULL REFERENCES discharge_clearances(id) ON DELETE RESTRICT,
    doctor_user_id UUID,
    doctor_profile_id UUID REFERENCES doctor_profiles(id) ON DELETE RESTRICT,
    authorization_type VARCHAR(30) NOT NULL
        CHECK (authorization_type IN ('TREATING_DOCTOR', 'COVERING_DOCTOR', 'LEGACY_UNVERIFIED')),
    event_type VARCHAR(30) NOT NULL
        CHECK (event_type IN ('DECISION', 'REVIEW_REQUESTED', 'LEGACY_DECISION')),
    decision VARCHAR(30) CHECK (decision IN ('APPROVED', 'REJECTED')),
    decided_at TIMESTAMPTZ NOT NULL,
    remarks TEXT NOT NULL CHECK (NULLIF(BTRIM(remarks), '') IS NOT NULL),
    covering_authorization_id UUID
        REFERENCES ipd_covering_doctor_authorizations(id) ON DELETE RESTRICT,
    previous_decision_id UUID
        REFERENCES ipd_medical_clearance_decisions(id) ON DELETE RESTRICT,
    CONSTRAINT ck_ipd_medical_clearance_event_decision
        CHECK ((event_type IN ('DECISION', 'LEGACY_DECISION') AND decision IS NOT NULL)
            OR (event_type = 'REVIEW_REQUESTED' AND decision IS NULL))
);

CREATE INDEX ix_ipd_medical_clearance_decisions_history
    ON ipd_medical_clearance_decisions
        (organization_id, branch_id, admission_id, decided_at, id);

CREATE TRIGGER immutable_ipd_medical_clearance_decisions
    BEFORE UPDATE OR DELETE ON ipd_medical_clearance_decisions
    FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();

INSERT INTO ipd_medical_clearance_decisions (
    id, organization_id, branch_id, admission_id, clearance_id,
    doctor_user_id, authorization_type, event_type, decision, decided_at, remarks
)
SELECT gen_random_uuid(), c.organization_id, c.branch_id, c.admission_id, c.id,
       h.actor_id, 'LEGACY_UNVERIFIED', 'LEGACY_DECISION',
       CASE h.status WHEN 'CLEARED' THEN 'APPROVED' ELSE h.status END,
       h.recorded_at,
       COALESCE(NULLIF(BTRIM(h.reason), ''),
           'Historical medical decision imported; doctor assignment could not be verified.')
FROM discharge_clearance_history h
JOIN discharge_clearances c ON c.id = h.clearance_id
WHERE h.clearance_type = 'MEDICAL'
  AND h.status IN ('CLEARED', 'REJECTED');

INSERT INTO discharge_clearance_history (
    id, clearance_id, organization_id, branch_id, admission_id, clearance_type,
    status, actor_id, reason, recorded_at
)
SELECT gen_random_uuid(), c.id, c.organization_id, c.branch_id, c.admission_id, 'MEDICAL',
       'PENDING', NULL,
       'Prior approval requires review by an admission-authorized doctor.',
       NOW()
FROM discharge_clearances c
WHERE c.clearance_type = 'MEDICAL' AND c.status = 'CLEARED';

UPDATE discharge_clearances
SET status = 'PENDING',
    cleared_by = NULL,
    cleared_at = NULL,
    notes = 'Prior approval requires review by an admission-authorized doctor.',
    updated_at = NOW()
WHERE clearance_type = 'MEDICAL' AND status = 'CLEARED';

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'IPD_MEDICAL_CLEARANCE_APPROVE'
WHERE r.code = 'DOCTOR'
  AND r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
