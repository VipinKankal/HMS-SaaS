ALTER TABLE appointments ADD COLUMN consultation_fee_type VARCHAR(20);
ALTER TABLE appointments ADD COLUMN follow_up_original_consultation_id UUID;
CREATE INDEX ix_completed_consultation_follow_up ON consultations(doctor_id,completed_at DESC) WHERE status='COMPLETED';
CREATE INDEX ix_opd_follow_up_patient ON opd_visits(organization_id,branch_id,patient_id,doctor_id);
CREATE TABLE doctor_follow_up_restrictions (
 organization_id UUID NOT NULL, branch_id UUID NOT NULL, doctor_id UUID NOT NULL, patient_id UUID NOT NULL,
 allowed_days INTEGER NOT NULL CHECK(allowed_days BETWEEN 0 AND 7), blocked BOOLEAN NOT NULL DEFAULT false,
 reason VARCHAR(500) NOT NULL, updated_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_by UUID NOT NULL,
 PRIMARY KEY(organization_id,branch_id,doctor_id,patient_id)
);
