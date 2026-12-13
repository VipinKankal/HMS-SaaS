ALTER TABLE refresh_tokens
    ADD COLUMN recovery_secret_hash VARCHAR(64),
    ADD COLUMN recovery_issued_at TIMESTAMPTZ,
    ADD COLUMN recovery_expires_at TIMESTAMPTZ;

ALTER TABLE refresh_tokens
    ADD CONSTRAINT chk_refresh_tokens_recovery_metadata
    CHECK (
        (
            recovery_secret_hash IS NULL
            AND recovery_issued_at IS NULL
            AND recovery_expires_at IS NULL
        )
        OR
        (
            recovery_secret_hash IS NOT NULL
            AND recovery_secret_hash ~ '^[0-9a-f]{64}$'
            AND recovery_issued_at IS NOT NULL
            AND recovery_expires_at IS NOT NULL
            AND recovery_expires_at > recovery_issued_at
            AND recovery_expires_at <= recovery_issued_at + INTERVAL '30 days'
        )
    );

CREATE UNIQUE INDEX uq_refresh_tokens_recovery_secret_hash
    ON refresh_tokens (recovery_secret_hash)
    WHERE recovery_secret_hash IS NOT NULL;

CREATE INDEX ix_refresh_tokens_recovery_expiry
    ON refresh_tokens (recovery_expires_at)
    WHERE recovery_secret_hash IS NOT NULL;

DO $$
DECLARE
    duplicate_count BIGINT;
BEGIN
    SELECT COUNT(*)
      INTO duplicate_count
      FROM (
          SELECT entity_id
          FROM audit_logs
          WHERE module = 'AUTH_SESSION'
            AND action = 'SESSION_REVOKED'
            AND entity_type = 'HospitalSession'
            AND entity_id IS NOT NULL
          GROUP BY entity_id
          HAVING COUNT(*) > 1
      ) duplicate_events;

    IF duplicate_count > 0 THEN
        RAISE EXCEPTION
            'V181 preflight failed: duplicate canonical AUTH_SESSION/SESSION_REVOKED/HospitalSession audit events exist for % session IDs',
            duplicate_count
            USING ERRCODE = '23505';
    END IF;
END;
$$;

CREATE UNIQUE INDEX uq_audit_logs_hospital_session_revoked
    ON audit_logs (entity_id)
    WHERE module = 'AUTH_SESSION'
      AND action = 'SESSION_REVOKED'
      AND entity_type = 'HospitalSession'
      AND entity_id IS NOT NULL;
