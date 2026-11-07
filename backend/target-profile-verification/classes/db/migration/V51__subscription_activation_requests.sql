ALTER TABLE subscriptions
    ADD COLUMN activation_requested_at TIMESTAMPTZ,
    ADD COLUMN activation_requested_by UUID;

ALTER TABLE subscriptions
    ADD CONSTRAINT fk_subscriptions_activation_requested_by
        FOREIGN KEY (activation_requested_by) REFERENCES users (id)
        ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE;

CREATE INDEX ix_subscriptions_activation_requests
    ON subscriptions (status, activation_requested_at)
    WHERE activation_requested_at IS NOT NULL;
