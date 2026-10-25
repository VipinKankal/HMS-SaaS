-- A correction is a new record; original content remains available for audit.
ALTER TABLE clinical_notes ADD COLUMN previous_note_id UUID;
-- The consultation route already exists in Java but its relation was missing
-- from the original schema. Walk-in notes retain a nullable consultation.
ALTER TABLE clinical_notes ADD COLUMN consultation_id UUID;
ALTER TABLE clinical_notes ADD CONSTRAINT fk_clinical_note_previous
    FOREIGN KEY (previous_note_id) REFERENCES clinical_notes(id);
CREATE UNIQUE INDEX uq_clinical_note_correction ON clinical_notes(previous_note_id)
    WHERE previous_note_id IS NOT NULL;
