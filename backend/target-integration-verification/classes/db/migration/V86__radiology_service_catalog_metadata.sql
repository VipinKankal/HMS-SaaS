-- Additive radiology service catalog metadata columns. All nullable; no clinical rules inferred.
ALTER TABLE radiology_procedures ADD COLUMN modality_id UUID REFERENCES radiology_modalities(id);
ALTER TABLE radiology_procedures ADD COLUMN body_part VARCHAR(100);
ALTER TABLE radiology_procedures ADD COLUMN imaging_protocol TEXT;
ALTER TABLE radiology_procedures ADD COLUMN contrast_requirement VARCHAR(50);
ALTER TABLE radiology_procedures ADD COLUMN patient_preparation TEXT;
ALTER TABLE radiology_procedures ADD COLUMN reporting_turnaround VARCHAR(100);
ALTER TABLE radiology_procedures ADD COLUMN equipment_requirements TEXT;
ALTER TABLE radiology_procedures ADD COLUMN reporting_department VARCHAR(100);
ALTER TABLE radiology_procedures ADD COLUMN safety_flags TEXT;
ALTER TABLE radiology_procedures ADD COLUMN eligibility_notes TEXT;
ALTER TABLE radiology_procedures ADD COLUMN description TEXT;
ALTER TABLE radiology_procedures ADD COLUMN internal_notes TEXT;
