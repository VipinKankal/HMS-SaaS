-- SEC-021: session security. Refresh tokens double as server-side session records, so
-- capture the originating client metadata to let users review and selectively revoke
-- their active sessions (spec 39). Metadata is advisory and never used for authorization.

ALTER TABLE refresh_tokens ADD COLUMN ip_address VARCHAR(100);
ALTER TABLE refresh_tokens ADD COLUMN user_agent TEXT;