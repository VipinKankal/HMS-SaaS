-- NOTIF-03/04: in-app notification read state (spec 63).
-- A notification row is the durable, per-recipient record; read_at records when the recipient
-- acknowledged it in-app so unread counts and read-all operations are queryable.

ALTER TABLE notifications
    ADD COLUMN read_at TIMESTAMPTZ;
