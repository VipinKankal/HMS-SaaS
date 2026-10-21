-- PACS/DICOM identifier uniqueness (§33, §34): the DICOM UID chain must remain unambiguous.
-- DICOM UIDs are generated server-side; these constraints guarantee no two records share an
-- identifier even under concurrent registration or synchronization.

ALTER TABLE dicom_studies
    ADD CONSTRAINT uq_dicom_studies_study_uid UNIQUE (study_instance_uid);

ALTER TABLE dicom_studies
    ADD CONSTRAINT uq_dicom_studies_radiology_study UNIQUE (radiology_study_id);

ALTER TABLE dicom_series
    ADD CONSTRAINT uq_dicom_series_series_uid UNIQUE (series_instance_uid);

ALTER TABLE dicom_instances
    ADD CONSTRAINT uq_dicom_instances_sop_uid UNIQUE (sop_instance_uid);
