ALTER TABLE admissions
    ADD COLUMN admission_source VARCHAR(50),
    ADD COLUMN admission_priority VARCHAR(30),
    ADD COLUMN attending_doctor_id UUID,
    ADD COLUMN referring_doctor_name VARCHAR(150),
    ADD COLUMN referring_hospital VARCHAR(200),
    ADD COLUMN department_specialty VARCHAR(150),
    ADD COLUMN referral_notes TEXT;

UPDATE admissions AS a
SET admission_type_code = UPPER(BTRIM(t.code))
FROM admission_types AS t
WHERE t.id = a.admission_type_id
  AND t.organization_id IS NOT DISTINCT FROM a.organization_id
  AND UPPER(BTRIM(t.code)) IN ('PLANNED', 'DIRECT');
