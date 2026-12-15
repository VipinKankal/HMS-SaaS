-- Keep the UUID relationship intact; only recognized canonical codes are backfilled.
-- Unknown, custom, unlinked, and null historical values remain unchanged.
ALTER TABLE admissions
    ADD COLUMN admission_type_code VARCHAR(50);

UPDATE admissions AS a
SET admission_type_code = UPPER(BTRIM(t.code))
FROM admission_types AS t
WHERE t.id = a.admission_type_id
  AND t.organization_id IS NOT DISTINCT FROM a.organization_id
  AND UPPER(BTRIM(t.code)) IN (
      'EMERGENCY',
      'ELECTIVE',
      'MEDICAL',
      'SURGICAL',
      'MATERNITY',
      'DAY_CARE',
      'OBSERVATION',
      'TRANSFER'
  );
