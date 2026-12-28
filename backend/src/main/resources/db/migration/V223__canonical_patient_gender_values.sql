-- Migrate the former UI/API code to the canonical patient-facing value.
UPDATE gender_masters legacy
SET code = 'PREFER_NOT_TO_SAY', name = 'Prefer not to say', status = 'ACTIVE', updated_at = NOW()
WHERE UPPER(legacy.code) = 'UNDISCLOSED'
  AND NOT EXISTS (
      SELECT 1 FROM gender_masters canonical
      WHERE UPPER(canonical.code) = 'PREFER_NOT_TO_SAY'
  );

-- If both catalog codes already exist, keep existing patient references valid
-- by repointing them before removing the legacy duplicate.
UPDATE patients patient
SET gender_id = canonical.id
FROM gender_masters legacy, gender_masters canonical
WHERE UPPER(legacy.code) = 'UNDISCLOSED'
  AND UPPER(canonical.code) = 'PREFER_NOT_TO_SAY'
  AND patient.gender_id = legacy.id;

DELETE FROM gender_masters legacy
WHERE UPPER(legacy.code) = 'UNDISCLOSED'
  AND EXISTS (
      SELECT 1 FROM gender_masters canonical
      WHERE UPPER(canonical.code) = 'PREFER_NOT_TO_SAY'
  );

UPDATE gender_masters
SET name = CASE UPPER(code)
        WHEN 'MALE' THEN 'Male'
        WHEN 'FEMALE' THEN 'Female'
        WHEN 'NON_BINARY' THEN 'Non-binary'
        WHEN 'OTHER' THEN 'Other'
        WHEN 'UNKNOWN' THEN 'Unknown'
        WHEN 'PREFER_NOT_TO_SAY' THEN 'Prefer not to say'
    END,
    status = 'ACTIVE',
    updated_at = NOW()
WHERE UPPER(code) IN ('MALE', 'FEMALE', 'NON_BINARY', 'OTHER', 'UNKNOWN', 'PREFER_NOT_TO_SAY');

INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT '9a0b4c01-1f10-4c34-8e7f-000000000007'::uuid,
       'PREFER_NOT_TO_SAY', 'Prefer not to say', 'ACTIVE', NOW(), NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM gender_masters WHERE UPPER(code) = 'PREFER_NOT_TO_SAY'
);
