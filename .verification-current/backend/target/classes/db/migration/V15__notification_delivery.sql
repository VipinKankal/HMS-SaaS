-- Durable notification delivery support (spec 39, 53, 54, 56).
-- Notifications become a durable queue: a business event persists a PENDING row that commits
-- atomically with the business transaction, then an after-commit worker delivers it through the
-- configured provider with bounded retries and an auditable per-attempt log.

ALTER TABLE notifications
    ADD COLUMN recipient VARCHAR(255),
    ADD COLUMN attempt_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN max_attempts INTEGER NOT NULL DEFAULT 3,
    ADD COLUMN next_attempt_at TIMESTAMPTZ,
    ADD COLUMN last_error TEXT;

-- Dispatch poller: find PENDING notifications that are due for a (re)delivery attempt.
CREATE INDEX idx_notifications_dispatch
    ON notifications (status, next_attempt_at, scheduled_at);

-- Tenant-scoped listing.
CREATE INDEX idx_notifications_organization_created
    ON notifications (organization_id, created_at DESC);

-- Notification log lookups by notification.
CREATE INDEX idx_notification_logs_notification
    ON notification_logs (notification_id, attempted_at DESC);
