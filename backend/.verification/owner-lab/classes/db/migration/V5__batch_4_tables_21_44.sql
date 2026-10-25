-- Tables in this migration follow Document 02 in canonical table order.
-- Required YES/NO markers are mapped directly. Unspecified source nullability remains nullable pending field-level approval.
-- IDs are application-assigned UUIDs; timestamps have no database defaults per approved policy.

CREATE TABLE holidays (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    holiday_date DATE,
    name VARCHAR(150),
    description TEXT,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_holidays PRIMARY KEY (id)
);

CREATE TABLE patients (
    id UUID NOT NULL,
    organization_id UUID NOT NULL,
    uhid VARCHAR(100) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name VARCHAR(100) NOT NULL,
    date_of_birth DATE,
    gender_id UUID,
    blood_group_id UUID,
    marital_status VARCHAR(50),
    occupation VARCHAR(150),
    status VARCHAR(30) NOT NULL,
    deceased_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_patients PRIMARY KEY (id),
    CONSTRAINT uq_patients_organization_id_uhid UNIQUE (organization_id, uhid)
);

CREATE TABLE gender_masters (
    id UUID NOT NULL,
    code VARCHAR(30),
    name VARCHAR(100),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_gender_masters PRIMARY KEY (id)
);

CREATE TABLE blood_group_masters (
    id UUID NOT NULL,
    code VARCHAR(20),
    name VARCHAR(50),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_blood_group_masters PRIMARY KEY (id)
);

CREATE TABLE patient_contacts (
    id UUID NOT NULL,
    patient_id UUID,
    contact_type VARCHAR(50),
    contact_value VARCHAR(255),
    is_primary BOOLEAN,
    verified BOOLEAN,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_contacts PRIMARY KEY (id)
);

CREATE TABLE patient_identifiers (
    id UUID NOT NULL,
    patient_id UUID,
    identifier_type VARCHAR(100),
    identifier_value VARCHAR(255),
    issuing_authority VARCHAR(200),
    is_primary BOOLEAN,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_identifiers PRIMARY KEY (id)
);

CREATE TABLE doctor_profiles (
    id UUID NOT NULL,
    user_id UUID,
    medical_registration_number VARCHAR(100),
    specialization VARCHAR(200),
    qualification VARCHAR(300),
    experience_years NUMERIC(5,2),
    consultation_duration_minutes INTEGER,
    bio TEXT,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_doctor_profiles PRIMARY KEY (id),
    CONSTRAINT uq_doctor_profiles_user_id UNIQUE (user_id)
);

CREATE TABLE doctor_fees (
    id UUID NOT NULL,
    doctor_id UUID,
    branch_id UUID,
    appointment_type_id UUID,
    fee NUMERIC(19,4),
    currency_code CHAR(3),
    effective_from TIMESTAMPTZ,
    effective_to TIMESTAMPTZ,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_doctor_fees PRIMARY KEY (id)
);

CREATE TABLE doctor_schedules (
    id UUID NOT NULL,
    doctor_id UUID,
    branch_id UUID,
    department_id UUID,
    day_of_week SMALLINT,
    start_time TIME,
    end_time TIME,
    slot_duration_minutes INTEGER,
    effective_from DATE,
    effective_to DATE,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_doctor_schedules PRIMARY KEY (id)
);

CREATE TABLE doctor_leaves (
    id UUID NOT NULL,
    doctor_id UUID,
    branch_id UUID,
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
    reason VARCHAR(500),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_doctor_leaves PRIMARY KEY (id)
);

CREATE TABLE doctor_blocked_slots (
    id UUID NOT NULL,
    doctor_id UUID,
    branch_id UUID,
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
    reason VARCHAR(500),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_doctor_blocked_slots PRIMARY KEY (id)
);

CREATE TABLE appointment_types (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    name VARCHAR(100),
    code VARCHAR(50),
    duration_minutes INTEGER,
    default_fee NUMERIC(19,4),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_appointment_types PRIMARY KEY (id)
);

CREATE TABLE appointments (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    doctor_id UUID,
    department_id UUID,
    appointment_type_id UUID,
    appointment_number VARCHAR(100),
    scheduled_start_at TIMESTAMPTZ,
    scheduled_end_at TIMESTAMPTZ,
    status VARCHAR(40),
    reason TEXT,
    notes TEXT,
    booked_by UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_appointments PRIMARY KEY (id)
);

CREATE TABLE opd_visits (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    doctor_id UUID,
    department_id UUID,
    appointment_id UUID,
    visit_type_id UUID,
    visit_number VARCHAR(100),
    status VARCHAR(40),
    check_in_at TIMESTAMPTZ,
    consultation_started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_opd_visits PRIMARY KEY (id)
);

CREATE TABLE visit_types (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(100),
    code VARCHAR(50),
    description TEXT,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_visit_types PRIMARY KEY (id)
);

CREATE TABLE numbering_sequences (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    sequence_type VARCHAR(100),
    prefix VARCHAR(50),
    current_value BIGINT,
    reset_policy VARCHAR(50),
    last_reset_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_numbering_sequences PRIMARY KEY (id)
);

CREATE TABLE consultations (
    id UUID NOT NULL,
    opd_visit_id UUID,
    doctor_id UUID,
    chief_complaint TEXT,
    history_of_present_illness TEXT,
    examination_notes TEXT,
    assessment TEXT,
    plan TEXT,
    status VARCHAR(30),
    completed_at TIMESTAMPTZ,
    amended_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_consultations PRIMARY KEY (id)
);

CREATE TABLE clinical_notes (
    id UUID NOT NULL,
    patient_id UUID,
    opd_visit_id UUID,
    author_user_id UUID,
    note_type VARCHAR(100),
    content TEXT,
    version_number INTEGER,
    status VARCHAR(30),
    finalized_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_clinical_notes PRIMARY KEY (id)
);

CREATE TABLE diagnosis_masters (
    id UUID NOT NULL,
    code VARCHAR(100),
    name VARCHAR(250),
    description TEXT,
    coding_system VARCHAR(100),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_diagnosis_masters PRIMARY KEY (id)
);

CREATE TABLE diagnoses (
    id UUID NOT NULL,
    patient_id UUID,
    opd_visit_id UUID,
    diagnosis_master_id UUID,
    code_snapshot VARCHAR(100),
    name_snapshot VARCHAR(250),
    diagnosis_type VARCHAR(50),
    status VARCHAR(30),
    diagnosed_by UUID,
    diagnosed_at TIMESTAMPTZ,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_diagnoses PRIMARY KEY (id)
);

CREATE TABLE prescriptions (
    id UUID NOT NULL,
    patient_id UUID,
    opd_visit_id UUID,
    doctor_id UUID,
    prescription_number VARCHAR(100),
    status VARCHAR(30),
    notes TEXT,
    prescribed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_prescriptions PRIMARY KEY (id)
);

CREATE TABLE prescription_items (
    id UUID NOT NULL,
    prescription_id UUID,
    medicine_name VARCHAR(250),
    dosage VARCHAR(100),
    frequency VARCHAR(100),
    route VARCHAR(100),
    duration_value INTEGER,
    duration_unit VARCHAR(30),
    quantity NUMERIC(12,3),
    instructions TEXT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_prescription_items PRIMARY KEY (id)
);

CREATE TABLE patient_vitals (
    id UUID NOT NULL,
    patient_id UUID,
    opd_visit_id UUID,
    admission_id UUID,
    recorded_by UUID,
    recorded_at TIMESTAMPTZ,
    temperature NUMERIC(6,2),
    pulse_rate INTEGER,
    respiratory_rate INTEGER,
    systolic_bp INTEGER,
    diastolic_bp INTEGER,
    spo2 NUMERIC(5,2),
    weight NUMERIC(8,3),
    height NUMERIC(8,3),
    notes TEXT,
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_vitals PRIMARY KEY (id)
);

CREATE TABLE patient_consents (
    id UUID NOT NULL,
    patient_id UUID,
    consent_type VARCHAR(100),
    consent_version VARCHAR(50),
    status VARCHAR(30),
    consented_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    captured_by UUID,
    evidence_document_id UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_consents PRIMARY KEY (id)
);

