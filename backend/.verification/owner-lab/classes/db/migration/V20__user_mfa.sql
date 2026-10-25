-- SEC-046: multi-factor authentication (TOTP, spec 74).
-- The shared TOTP secret is stored AES-256-GCM encrypted; the encryption key is supplied
-- only via environment (HMS_SECURITY_MFA_ENCRYPTION_KEY) and never committed. MFA is
-- opt-in per user and globally feature-gated (hms.security.mfa.enabled, default false).

CREATE TABLE user_mfa (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    method VARCHAR(20) NOT NULL,
    secret_encrypted VARCHAR(1000) NOT NULL,
    enabled BOOLEAN NOT NULL,
    confirmed_at TIMESTAMPTZ,
    last_used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_user_mfa PRIMARY KEY (id),
    CONSTRAINT uq_user_mfa_user UNIQUE (user_id)
);

ALTER TABLE user_mfa
    ADD CONSTRAINT fk_user_mfa_user
    FOREIGN KEY (user_id) REFERENCES users (id);