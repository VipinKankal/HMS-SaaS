-- SEC-045: Break-glass emergency access (spec §72-73).
-- A grant is time-boxed, reason-bound and opt-in; it is never a role-permission bypass.
-- Each grant is scoped (read-only for now) and its life-cycle (granted / used / revoked)
-- is written to the append-only audit log.

CREATE TABLE break_glass_grants (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    scope VARCHAR(50) NOT NULL,
    reason TEXT NOT NULL,
    granted_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_break_glass_grants PRIMARY KEY (id),
    CONSTRAINT fk_break_glass_grants_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_break_glass_grants_user_active ON break_glass_grants (user_id, expires_at);