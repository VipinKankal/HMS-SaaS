-- Keep generated code immutable without referencing columns that do not exist
-- on the current table row record.
CREATE OR REPLACE FUNCTION protect_catalog_service_code() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF TG_TABLE_NAME IN ('rooms', 'beds') THEN
    IF NEW.service_code IS DISTINCT FROM OLD.service_code THEN
      RAISE EXCEPTION 'Generated service code is immutable';
    END IF;
  ELSE
    IF NEW.code IS DISTINCT FROM OLD.code THEN
      RAISE EXCEPTION 'Generated service code is immutable';
    END IF;
  END IF;
  RETURN NEW;
END $$;
