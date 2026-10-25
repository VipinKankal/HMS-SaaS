-- A hospital slug is a platform-wide routing identity, not a branch identity.
ALTER TABLE organizations ADD COLUMN slug VARCHAR(63);
UPDATE organizations
   SET slug = lower(regexp_replace(regexp_replace(code, '[^a-zA-Z0-9]+', '-', 'g'), '(^-+|-+$)', '', 'g'))
 WHERE slug IS NULL;
ALTER TABLE organizations ADD CONSTRAINT uq_organizations_slug UNIQUE (slug);
CREATE INDEX ix_notifications_event_type ON notifications (event_type);
