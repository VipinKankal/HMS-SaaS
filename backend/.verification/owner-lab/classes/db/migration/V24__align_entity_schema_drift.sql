-- Align Flyway schema with the current JPA entity mappings (entity/schema drift).
-- Hibernate schema validation (ddl-auto=validate) aborts on the first column an entity
-- maps but the database lacks, so these gaps were previously hidden while integration
-- tests were skipped.
--
-- BWF-143 payment retry: PatientPaymentTransaction.referenceNumber is populated when a
-- failed gateway attempt is retried as a new transaction row.
ALTER TABLE patient_payment_transactions
    ADD COLUMN reference_number VARCHAR(50);

-- Radiology study snapshot: procedure/accession captured from the parent order at
-- scheduling time, plus the server-side DICOM UID chain returned by the study API.
ALTER TABLE radiology_studies
    ADD COLUMN procedure_id UUID,
    ADD COLUMN study_instance_uid VARCHAR(200),
    ADD COLUMN series_instance_uid VARCHAR(200),
    ADD COLUMN sop_instance_uid VARCHAR(200),
    ADD COLUMN accession_number VARCHAR(100);

-- SEC-046 MFA optimistic locking: UserMfa carries a @Version counter.
ALTER TABLE user_mfa
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
