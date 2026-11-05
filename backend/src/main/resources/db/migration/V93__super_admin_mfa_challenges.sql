-- SEC-023: server-authoritative SUPER_ADMIN MFA login challenges.
-- Raw challenge credentials are never persisted; only SHA-256 hashes are stored.

CREATE TABLE auth_mfa_challenges (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    challenge_hash VARCHAR(64) NOT NULL,
    challenge_type VARCHAR(32) NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    invalidated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_auth_mfa_challenges PRIMARY KEY (id),
    CONSTRAINT uq_auth_mfa_challenges_hash UNIQUE (challenge_hash),
    CONSTRAINT ck_auth_mfa_challenges_attempts CHECK (failed_attempts >= 0 AND failed_attempts <= 5),
    CONSTRAINT fk_auth_mfa_challenges_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX ix_auth_mfa_challenges_user_active
    ON auth_mfa_challenges (user_id, expires_at)
    WHERE consumed_at IS NULL AND invalidated_at IS NULL;
