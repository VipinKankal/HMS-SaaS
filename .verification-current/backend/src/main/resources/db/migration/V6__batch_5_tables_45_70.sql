-- Tables in this migration follow Document 02 in canonical table order.
-- Required YES/NO markers are mapped directly. Unspecified source nullability remains nullable pending field-level approval.
-- IDs are application-assigned UUIDs; timestamps have no database defaults per approved policy.

CREATE TABLE admission_types (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(100),
    code VARCHAR(50),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_admission_types PRIMARY KEY (id)
);

CREATE TABLE admissions (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    admission_type_id UUID,
    admission_number VARCHAR(100),
    admitting_doctor_id UUID,
    admitted_at TIMESTAMPTZ,
    discharge_at TIMESTAMPTZ,
    status VARCHAR(30),
    reason TEXT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_admissions PRIMARY KEY (id)
);

CREATE TABLE wards (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    name VARCHAR(150),
    code VARCHAR(50),
    ward_type VARCHAR(100),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_wards PRIMARY KEY (id)
);

CREATE TABLE rooms (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    ward_id UUID,
    room_number VARCHAR(50),
    room_type VARCHAR(100),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_rooms PRIMARY KEY (id)
);

CREATE TABLE beds (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    ward_id UUID,
    room_id UUID,
    bed_number VARCHAR(50),
    bed_type VARCHAR(100),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_beds PRIMARY KEY (id)
);

CREATE TABLE bed_assignments (
    id UUID NOT NULL,
    admission_id UUID,
    bed_id UUID,
    assigned_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    status VARCHAR(30),
    assigned_by UUID,
    release_reason VARCHAR(500),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_bed_assignments PRIMARY KEY (id)
);

CREATE TABLE admission_doctors (
    id UUID NOT NULL,
    admission_id UUID,
    doctor_id UUID,
    role_type VARCHAR(100),
    is_primary BOOLEAN,
    assigned_at TIMESTAMPTZ,
    removed_at TIMESTAMPTZ,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_admission_doctors PRIMARY KEY (id)
);

CREATE TABLE discharges (
    id UUID NOT NULL,
    admission_id UUID,
    discharge_number VARCHAR(100),
    discharge_type VARCHAR(100),
    diagnosis_summary TEXT,
    treatment_summary TEXT,
    discharge_condition TEXT,
    instructions TEXT,
    follow_up_instructions TEXT,
    status VARCHAR(30),
    finalized_by UUID,
    finalized_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_discharges PRIMARY KEY (id)
);

CREATE TABLE sample_types (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(100),
    code VARCHAR(50),
    container_type VARCHAR(100),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_sample_types PRIMARY KEY (id)
);

CREATE TABLE lab_test_masters (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(200),
    code VARCHAR(100),
    description TEXT,
    sample_type_id UUID,
    price NUMERIC(19,4),
    turnaround_minutes INTEGER,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_test_masters PRIMARY KEY (id)
);

CREATE TABLE lab_orders (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    opd_visit_id UUID,
    admission_id UUID,
    ordered_by UUID,
    order_number VARCHAR(100),
    status VARCHAR(30),
    ordered_at TIMESTAMPTZ,
    priority VARCHAR(50),
    clinical_notes TEXT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_orders PRIMARY KEY (id)
);

CREATE TABLE lab_order_items (
    id UUID NOT NULL,
    lab_order_id UUID,
    lab_test_master_id UUID,
    test_code_snapshot VARCHAR(100),
    test_name_snapshot VARCHAR(200),
    price_snapshot NUMERIC(19,4),
    status VARCHAR(40),
    priority VARCHAR(50),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_order_items PRIMARY KEY (id)
);

CREATE TABLE lab_samples (
    id UUID NOT NULL,
    lab_order_id UUID,
    sample_type_id UUID,
    barcode VARCHAR(150),
    collected_by UUID,
    collected_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    rejected_at TIMESTAMPTZ,
    rejection_reason VARCHAR(500),
    status VARCHAR(40),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_samples PRIMARY KEY (id)
);

CREATE TABLE lab_results (
    id UUID NOT NULL,
    lab_order_item_id UUID,
    entered_by UUID,
    verified_by UUID,
    finalized_by UUID,
    status VARCHAR(40),
    result_summary TEXT,
    entered_at TIMESTAMPTZ,
    verified_at TIMESTAMPTZ,
    finalized_at TIMESTAMPTZ,
    amended_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_results PRIMARY KEY (id)
);

CREATE TABLE lab_result_values (
    id UUID NOT NULL,
    lab_result_id UUID,
    parameter_name VARCHAR(200),
    value_text TEXT,
    numeric_value NUMERIC(19,6),
    unit VARCHAR(50),
    reference_range VARCHAR(200),
    abnormal_flag VARCHAR(30),
    sequence_number INTEGER,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_result_values PRIMARY KEY (id)
);

CREATE TABLE lab_reports (
    id UUID NOT NULL,
    lab_order_id UUID,
    report_number VARCHAR(100),
    status VARCHAR(40),
    generated_at TIMESTAMPTZ,
    finalized_at TIMESTAMPTZ,
    amended_at TIMESTAMPTZ,
    document_id UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_lab_reports PRIMARY KEY (id)
);

CREATE TABLE modality_types (
    id UUID NOT NULL,
    code VARCHAR(50),
    name VARCHAR(100),
    description TEXT,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_modality_types PRIMARY KEY (id)
);

CREATE TABLE radiology_modalities (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    modality_type_id UUID,
    name VARCHAR(150),
    code VARCHAR(100),
    ae_title VARCHAR(100),
    location VARCHAR(255),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_radiology_modalities PRIMARY KEY (id)
);

CREATE TABLE radiology_procedure_categories (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(150),
    code VARCHAR(50),
    description TEXT,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_radiology_procedure_categories PRIMARY KEY (id)
);

CREATE TABLE radiology_procedures (
    id UUID NOT NULL,
    organization_id UUID,
    category_id UUID,
    name VARCHAR(200),
    code VARCHAR(100),
    price NUMERIC(19,4),
    duration_minutes INTEGER,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_radiology_procedures PRIMARY KEY (id)
);

CREATE TABLE radiology_orders (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    opd_visit_id UUID,
    admission_id UUID,
    procedure_id UUID,
    ordered_by UUID,
    accession_number VARCHAR(100),
    status VARCHAR(40),
    priority VARCHAR(50),
    clinical_indication TEXT,
    ordered_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_radiology_orders PRIMARY KEY (id)
);

CREATE TABLE radiology_studies (
    id UUID NOT NULL,
    radiology_order_id UUID,
    modality_id UUID,
    performed_at TIMESTAMPTZ,
    status VARCHAR(40),
    technician_user_id UUID,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_radiology_studies PRIMARY KEY (id)
);

CREATE TABLE radiology_reports (
    id UUID NOT NULL,
    radiology_study_id UUID,
    radiologist_id UUID,
    report_number VARCHAR(100),
    findings TEXT,
    impression TEXT,
    status VARCHAR(40),
    preliminary_at TIMESTAMPTZ,
    finalized_at TIMESTAMPTZ,
    amended_at TIMESTAMPTZ,
    document_id UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_radiology_reports PRIMARY KEY (id)
);

CREATE TABLE dicom_studies (
    id UUID NOT NULL,
    radiology_study_id UUID,
    study_instance_uid VARCHAR(200),
    accession_number VARCHAR(100),
    patient_id UUID,
    pacs_system VARCHAR(100),
    pacs_study_id VARCHAR(255),
    study_date DATE,
    study_description VARCHAR(500),
    status VARCHAR(40),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_dicom_studies PRIMARY KEY (id)
);

CREATE TABLE dicom_series (
    id UUID NOT NULL,
    dicom_study_id UUID,
    series_instance_uid VARCHAR(200),
    series_number VARCHAR(50),
    modality VARCHAR(50),
    series_description VARCHAR(500),
    pacs_series_id VARCHAR(255),
    status VARCHAR(40),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_dicom_series PRIMARY KEY (id)
);

CREATE TABLE dicom_instances (
    id UUID NOT NULL,
    dicom_series_id UUID,
    sop_instance_uid VARCHAR(200),
    instance_number VARCHAR(50),
    pacs_instance_id VARCHAR(255),
    storage_reference VARCHAR(1000),
    status VARCHAR(40),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_dicom_instances PRIMARY KEY (id)
);

