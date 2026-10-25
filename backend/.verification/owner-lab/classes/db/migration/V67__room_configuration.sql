-- Nullable additions preserve legacy room records; no backfill or deletion.
ALTER TABLE rooms ADD COLUMN room_name VARCHAR(150);
ALTER TABLE rooms ADD COLUMN location VARCHAR(150);
ALTER TABLE rooms ADD COLUMN capacity INTEGER CHECK (capacity IS NULL OR capacity >= 1);
ALTER TABLE rooms ADD COLUMN eligibility VARCHAR(30);
ALTER TABLE rooms ADD COLUMN facilities VARCHAR(250);
ALTER TABLE rooms ADD COLUMN notes VARCHAR(2000);
