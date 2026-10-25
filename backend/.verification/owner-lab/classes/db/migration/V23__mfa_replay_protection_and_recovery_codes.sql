-- SEC-046: MFA enhancements - TOTP replay protection and recovery codes
-- Add last_verified_counter to user_mfa for TOTP replay protection
-- Create user_mfa_recovery_codes table for recovery codes

-- Add last_verified_counter column to user_mfa
ALTER TABLE user_mfa
    ADD COLUMN last_verified_counter BIGINT;

-- Create recovery codes table
CREATE TABLE user_mfa_recovery_codes (
    id UUID NOT NULL,
    user_mfa_id UUID NOT NULL,
    code_hash VARCHAR(100) NOT NULL,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_user_mfa_recovery_codes PRIMARY KEY (id),
    CONSTRAINT fk_user_mfa_recovery_codes_user_mfa
        FOREIGN KEY (user_mfa_id) REFERENCES user_mfa (id)
);

CREATE INDEX idx_user_mfa_recovery_codes_user_mfa ON user_mfa_recovery_codes (user_mfa_id);