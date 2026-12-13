DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM refresh_tokens
        WHERE recovery_secret_hash IS NOT NULL
           OR recovery_issued_at IS NOT NULL
           OR recovery_expires_at IS NOT NULL
    ) THEN
        RAISE EXCEPTION
            'V182 preflight failed: recovery metadata exists on sessions whose protocol cannot be proven';
    END IF;
END;
$$;

ALTER TABLE refresh_tokens
    ADD COLUMN session_protocol VARCHAR(32) NOT NULL DEFAULT 'LEGACY';

ALTER TABLE refresh_tokens
    ADD CONSTRAINT chk_refresh_tokens_session_protocol
    CHECK (session_protocol IN ('LEGACY', 'HOSPITAL_V2'));

ALTER TABLE refresh_tokens
    ADD CONSTRAINT chk_refresh_tokens_recovery_protocol
    CHECK (
        session_protocol = 'HOSPITAL_V2'
        OR (
            recovery_secret_hash IS NULL
            AND recovery_issued_at IS NULL
            AND recovery_expires_at IS NULL
        )
    );
