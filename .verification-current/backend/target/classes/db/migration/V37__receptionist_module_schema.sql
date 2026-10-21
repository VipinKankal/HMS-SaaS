-- V37: Receptionist module schema - admission requests, discharge clearances,
-- transfer requests, attendant passes, worklist tasks, shift handovers.

-- ============================================================
-- ADMISSION REQUESTS (5-step workflow)
-- ============================================================
CREATE TABLE admission_requests (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    doctor_id UUID NOT NULL,
    admitting_doctor_id UUID,
    admission_type_id UUID,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    priority VARCHAR(20) DEFAULT 'NORMAL',
    preferred_ward_id UUID,
    preferred_bed_id UUID,
    attendant_name VARCHAR(200),
    attendant_phone VARCHAR(50),
    attendant_relationship VARCHAR(100),
    emergency_contact_name VARCHAR(200),
    emergency_contact_phone VARCHAR(50),
    consent_document_id UUID,
    reason TEXT,
    rejection_reason TEXT,
    requested_by UUID NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    approved_by UUID,
    approved_at TIMESTAMPTZ,
    finalized_by UUID,
    finalized_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_admission_req_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_admission_req_branch FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT fk_admission_req_patient FOREIGN KEY (patient_id) REFERENCES patients(id),
    CONSTRAINT fk_admission_req_doctor FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id)
);

CREATE INDEX idx_admission_requests_org_branch ON admission_requests(organization_id, branch_id);
CREATE INDEX idx_admission_requests_status ON admission_requests(status);
CREATE INDEX idx_admission_requests_patient ON admission_requests(patient_id);

-- ============================================================
-- ADMISSION STATUS HISTORY
-- ============================================================
CREATE TABLE admission_request_status_history (
    id UUID PRIMARY KEY,
    admission_request_id UUID NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    changed_by UUID NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reason TEXT,
    CONSTRAINT fk_admission_req_hist FOREIGN KEY (admission_request_id) REFERENCES admission_requests(id) ON DELETE CASCADE
);

CREATE INDEX idx_admission_req_hist ON admission_request_status_history(admission_request_id);

-- ============================================================
-- DOCTOR ADMISSION ADVICE
-- ============================================================
CREATE TABLE doctor_admission_advice (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    doctor_id UUID NOT NULL,
    advice_type VARCHAR(50) NOT NULL,
    clinical_notes TEXT,
    recommended_ward_id UUID,
    recommended_admission_type VARCHAR(50),
    priority VARCHAR(20) DEFAULT 'NORMAL',
    status VARCHAR(30) DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    CONSTRAINT fk_advice_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_advice_patient FOREIGN KEY (patient_id) REFERENCES patients(id),
    CONSTRAINT fk_advice_doctor FOREIGN KEY (doctor_id) REFERENCES doctor_profiles(id)
);

CREATE INDEX idx_advice_org_branch ON doctor_admission_advice(organization_id, branch_id);
CREATE INDEX idx_advice_patient ON doctor_admission_advice(patient_id);
CREATE INDEX idx_advice_doctor ON doctor_admission_advice(doctor_id);

-- ============================================================
-- DISCHARGE CLEARANCES
-- ============================================================
CREATE TABLE discharge_clearances (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    admission_id UUID NOT NULL,
    clearance_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    cleared_by UUID,
    cleared_at TIMESTAMPTZ,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_discharge_clearance_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_discharge_clearance_admission FOREIGN KEY (admission_id) REFERENCES admissions(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_discharge_clearance_type ON discharge_clearances(admission_id, clearance_type);
CREATE INDEX idx_discharge_clearance_org ON discharge_clearances(organization_id, branch_id);

-- ============================================================
-- BED TRANSFER REQUESTS
-- ============================================================
CREATE TABLE bed_transfer_requests (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    admission_id UUID NOT NULL,
    from_bed_id UUID NOT NULL,
    to_bed_id UUID NOT NULL,
    transfer_reason TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    requested_by UUID NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    approved_by UUID,
    approved_at TIMESTAMPTZ,
    rejected_by UUID,
    rejected_at TIMESTAMPTZ,
    rejection_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_transfer_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_transfer_admission FOREIGN KEY (admission_id) REFERENCES admissions(id) ON DELETE CASCADE
);

CREATE INDEX idx_transfer_org_branch ON bed_transfer_requests(organization_id, branch_id);
CREATE INDEX idx_transfer_status ON bed_transfer_requests(status);

-- ============================================================
-- ATTENDANT PASSES
-- ============================================================
CREATE TABLE attendant_passes (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    admission_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    attendant_name VARCHAR(200) NOT NULL,
    attendant_phone VARCHAR(50),
    attendant_relationship VARCHAR(100),
    pass_number VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    revoked_by UUID,
    revocation_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_pass_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_pass_admission FOREIGN KEY (admission_id) REFERENCES admissions(id) ON DELETE CASCADE,
    CONSTRAINT fk_pass_patient FOREIGN KEY (patient_id) REFERENCES patients(id)
);

CREATE UNIQUE INDEX uq_attendant_pass_number ON attendant_passes(organization_id, pass_number);
CREATE INDEX idx_attendant_pass_org ON attendant_passes(organization_id, branch_id);
CREATE INDEX idx_attendant_pass_status ON attendant_passes(status);

-- ============================================================
-- RECEPTIONIST TASKS
-- ============================================================
CREATE TABLE receptionist_tasks (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    task_type VARCHAR(50) NOT NULL,
    title VARCHAR(300) NOT NULL,
    description TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    priority VARCHAR(20) DEFAULT 'NORMAL',
    assigned_to UUID,
    patient_id UUID,
    appointment_id UUID,
    admission_id UUID,
    due_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    completed_by UUID,
    notes TEXT,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_task_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_task_patient FOREIGN KEY (patient_id) REFERENCES patients(id)
);

CREATE INDEX idx_task_org_branch ON receptionist_tasks(organization_id, branch_id);
CREATE INDEX idx_task_status ON receptionist_tasks(status);
CREATE INDEX idx_task_assigned ON receptionist_tasks(assigned_to);

-- ============================================================
-- SHIFT HANDOVERS
-- ============================================================
CREATE TABLE shift_handovers (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    shift_date DATE NOT NULL,
    handed_over_by UUID NOT NULL,
    handed_over_to UUID,
    notes TEXT,
    open_items_count INTEGER DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    submitted_at TIMESTAMPTZ,
    acknowledged_at TIMESTAMPTZ,
    acknowledged_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_handover_org FOREIGN KEY (organization_id) REFERENCES organizations(id)
);

CREATE INDEX idx_handover_org_branch ON shift_handovers(organization_id, branch_id);
CREATE INDEX idx_handover_date ON shift_handovers(shift_date);
CREATE INDEX idx_handover_status ON shift_handovers(status);
