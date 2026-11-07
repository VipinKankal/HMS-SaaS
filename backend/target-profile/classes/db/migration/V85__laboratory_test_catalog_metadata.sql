-- Additive laboratory test catalog metadata columns. All nullable; no clinical rules inferred.
ALTER TABLE lab_test_masters ADD COLUMN sample_container VARCHAR(100);
ALTER TABLE lab_test_masters ADD COLUMN collection_method VARCHAR(100);
ALTER TABLE lab_test_masters ADD COLUMN patient_preparation TEXT;
ALTER TABLE lab_test_masters ADD COLUMN fasting_instructions TEXT;
ALTER TABLE lab_test_masters ADD COLUMN methodology VARCHAR(100);
ALTER TABLE lab_test_masters ADD COLUMN test_parameters TEXT;
ALTER TABLE lab_test_masters ADD COLUMN measurement_units VARCHAR(100);
ALTER TABLE lab_test_masters ADD COLUMN reference_range_config TEXT;
ALTER TABLE lab_test_masters ADD COLUMN critical_value_policy TEXT;
ALTER TABLE lab_test_masters ADD COLUMN reporting_department VARCHAR(100);
ALTER TABLE lab_test_masters ADD COLUMN internal_notes TEXT;
