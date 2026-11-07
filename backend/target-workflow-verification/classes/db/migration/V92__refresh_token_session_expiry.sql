-- SEC-022: server-authoritative refresh-session expiry metadata.
-- Additive only. Existing sessions remain bounded by their current expires_at value;
-- application code must populate and enforce these fields before enabling the policy.

ALTER TABLE refresh_tokens
    ADD COLUMN idle_expires_at TIMESTAMPTZ,
    ADD COLUMN absolute_expires_at TIMESTAMPTZ,
    ADD COLUMN last_activity_at TIMESTAMPTZ;

CREATE INDEX ix_refresh_tokens_active_idle_expiry
    ON refresh_tokens (idle_expires_at)
    WHERE revoked_at IS NULL;

CREATE INDEX ix_refresh_tokens_active_absolute_expiry
    ON refresh_tokens (absolute_expires_at)
    WHERE revoked_at IS NULL;
