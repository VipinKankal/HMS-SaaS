-- Tables in this migration follow Document 02 in canonical table order.
-- Required YES/NO markers are mapped directly. Unspecified source nullability remains nullable pending field-level approval.
-- IDs are application-assigned UUIDs; timestamps have no database defaults per approved policy.

CREATE TABLE patient_charges (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    service_id UUID,
    opd_visit_id UUID,
    admission_id UUID,
    quantity NUMERIC(12,3),
    unit_price NUMERIC(19,4),
    gross_amount NUMERIC(19,4),
    charge_date TIMESTAMPTZ,
    status VARCHAR(30),
    created_by UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_charges PRIMARY KEY (id)
);

CREATE TABLE patient_bills (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    bill_number VARCHAR(100),
    status VARCHAR(40),
    gross_amount NUMERIC(19,4),
    discount_amount NUMERIC(19,4),
    taxable_amount NUMERIC(19,4),
    tax_amount NUMERIC(19,4),
    round_off NUMERIC(19,4),
    grand_total NUMERIC(19,4),
    paid_amount NUMERIC(19,4),
    outstanding_amount NUMERIC(19,4),
    issued_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_bills PRIMARY KEY (id)
);

CREATE TABLE patient_bill_items (
    id UUID NOT NULL,
    patient_bill_id UUID,
    patient_charge_id UUID,
    service_name_snapshot VARCHAR(250),
    quantity NUMERIC(12,3),
    unit_price NUMERIC(19,4),
    gross_amount NUMERIC(19,4),
    discount_amount NUMERIC(19,4),
    taxable_amount NUMERIC(19,4),
    tax_amount NUMERIC(19,4),
    total_amount NUMERIC(19,4),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_bill_items PRIMARY KEY (id)
);

CREATE TABLE patient_discounts (
    id UUID NOT NULL,
    patient_bill_id UUID,
    discount_type VARCHAR(50),
    description VARCHAR(500),
    percentage NUMERIC(8,4),
    amount NUMERIC(19,4),
    approved_by UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_discounts PRIMARY KEY (id)
);

CREATE TABLE patient_tax_records (
    id UUID NOT NULL,
    patient_bill_id UUID,
    patient_bill_item_id UUID,
    tax_name VARCHAR(100),
    tax_code VARCHAR(50),
    rate NUMERIC(8,4),
    taxable_amount NUMERIC(19,4),
    tax_amount NUMERIC(19,4),
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_tax_records PRIMARY KEY (id)
);

CREATE TABLE patient_adjustments (
    id UUID NOT NULL,
    patient_bill_id UUID,
    adjustment_type VARCHAR(50),
    amount NUMERIC(19,4),
    reason VARCHAR(500),
    approved_by UUID,
    created_by UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_adjustments PRIMARY KEY (id)
);

CREATE TABLE payment_methods (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(100),
    code VARCHAR(50),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_payment_methods PRIMARY KEY (id)
);

CREATE TABLE patient_payments (
    id UUID NOT NULL,
    patient_bill_id UUID,
    patient_id UUID,
    payment_method_id UUID,
    amount NUMERIC(19,4),
    currency_code CHAR(3),
    status VARCHAR(40),
    paid_at TIMESTAMPTZ,
    reference_number VARCHAR(255),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_payments PRIMARY KEY (id)
);

CREATE TABLE patient_payment_transactions (
    id UUID NOT NULL,
    patient_payment_id UUID,
    gateway_name VARCHAR(100),
    transaction_reference VARCHAR(255),
    gateway_request_id VARCHAR(255),
    gateway_response_code VARCHAR(100),
    amount NUMERIC(19,4),
    status VARCHAR(40),
    initiated_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    failure_reason TEXT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_payment_transactions PRIMARY KEY (id)
);

CREATE TABLE refund_methods (
    id UUID NOT NULL,
    organization_id UUID,
    name VARCHAR(100),
    code VARCHAR(50),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_refund_methods PRIMARY KEY (id)
);

CREATE TABLE patient_refunds (
    id UUID NOT NULL,
    patient_payment_id UUID,
    refund_method_id UUID,
    amount NUMERIC(19,4),
    reason VARCHAR(500),
    status VARCHAR(40),
    requested_by UUID,
    approved_by UUID,
    processed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_refunds PRIMARY KEY (id)
);

CREATE TABLE patient_receipts (
    id UUID NOT NULL,
    patient_payment_id UUID,
    receipt_number VARCHAR(100),
    document_id UUID,
    issued_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_receipts PRIMARY KEY (id)
);

CREATE TABLE saas_invoices (
    id UUID NOT NULL,
    company_id UUID,
    organization_id UUID,
    branch_id UUID,
    subscription_id UUID,
    invoice_number VARCHAR(100),
    status VARCHAR(40),
    subtotal NUMERIC(19,4),
    discount_amount NUMERIC(19,4),
    taxable_amount NUMERIC(19,4),
    tax_amount NUMERIC(19,4),
    round_off NUMERIC(19,4),
    grand_total NUMERIC(19,4),
    paid_amount NUMERIC(19,4),
    outstanding_amount NUMERIC(19,4),
    issued_at TIMESTAMPTZ,
    due_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_invoices PRIMARY KEY (id)
);

CREATE TABLE saas_invoice_items (
    id UUID NOT NULL,
    saas_invoice_id UUID,
    plan_id UUID,
    description VARCHAR(500),
    quantity NUMERIC(12,3),
    unit_price NUMERIC(19,4),
    price_snapshot NUMERIC(19,4),
    amount NUMERIC(19,4),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_invoice_items PRIMARY KEY (id)
);

CREATE TABLE saas_discounts (
    id UUID NOT NULL,
    saas_invoice_id UUID,
    discount_type VARCHAR(50),
    description VARCHAR(500),
    percentage NUMERIC(8,4),
    amount NUMERIC(19,4),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_discounts PRIMARY KEY (id)
);

CREATE TABLE saas_coupons (
    id UUID NOT NULL,
    company_id UUID,
    code VARCHAR(100),
    name VARCHAR(150),
    discount_type VARCHAR(50),
    discount_value NUMERIC(19,4),
    max_discount_amount NUMERIC(19,4),
    max_total_usages INTEGER,
    max_usages_per_organization INTEGER,
    valid_from TIMESTAMPTZ,
    valid_to TIMESTAMPTZ,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_coupons PRIMARY KEY (id)
);

CREATE TABLE saas_coupon_usages (
    id UUID NOT NULL,
    coupon_id UUID,
    organization_id UUID,
    branch_id UUID,
    saas_invoice_id UUID,
    discount_amount NUMERIC(19,4),
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_coupon_usages PRIMARY KEY (id)
);

CREATE TABLE saas_tax_records (
    id UUID NOT NULL,
    saas_invoice_id UUID,
    saas_invoice_item_id UUID,
    tax_name VARCHAR(100),
    tax_code VARCHAR(50),
    rate NUMERIC(8,4),
    taxable_amount NUMERIC(19,4),
    tax_amount NUMERIC(19,4),
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_tax_records PRIMARY KEY (id)
);

CREATE TABLE saas_payments (
    id UUID NOT NULL,
    saas_invoice_id UUID,
    organization_id UUID,
    amount NUMERIC(19,4),
    currency_code CHAR(3),
    status VARCHAR(40),
    paid_at TIMESTAMPTZ,
    reference_number VARCHAR(255),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_payments PRIMARY KEY (id)
);

CREATE TABLE saas_payment_transactions (
    id UUID NOT NULL,
    saas_payment_id UUID,
    gateway_name VARCHAR(100),
    transaction_reference VARCHAR(255),
    gateway_request_id VARCHAR(255),
    gateway_response_code VARCHAR(100),
    amount NUMERIC(19,4),
    status VARCHAR(40),
    initiated_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    failure_reason TEXT,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_payment_transactions PRIMARY KEY (id)
);

CREATE TABLE saas_refunds (
    id UUID NOT NULL,
    saas_payment_id UUID,
    amount NUMERIC(19,4),
    reason VARCHAR(500),
    status VARCHAR(40),
    requested_by UUID,
    approved_by UUID,
    processed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_refunds PRIMARY KEY (id)
);

CREATE TABLE saas_receipts (
    id UUID NOT NULL,
    saas_payment_id UUID,
    receipt_number VARCHAR(100),
    document_id UUID,
    issued_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_saas_receipts PRIMARY KEY (id)
);

CREATE TABLE notification_templates (
    id UUID NOT NULL,
    organization_id UUID,
    code VARCHAR(100),
    channel VARCHAR(30),
    subject_template VARCHAR(500),
    body_template TEXT,
    language_code VARCHAR(20),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_notification_templates PRIMARY KEY (id)
);

CREATE TABLE notifications (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    user_id UUID,
    patient_id UUID,
    template_id UUID,
    event_type VARCHAR(100),
    channel VARCHAR(30),
    title VARCHAR(500),
    body TEXT,
    status VARCHAR(40),
    scheduled_at TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_notifications PRIMARY KEY (id)
);

CREATE TABLE notification_logs (
    id UUID NOT NULL,
    notification_id UUID,
    provider_name VARCHAR(100),
    provider_message_id VARCHAR(255),
    attempt_number INTEGER,
    status VARCHAR(40),
    response_code VARCHAR(100),
    response_message TEXT,
    attempted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_notification_logs PRIMARY KEY (id)
);

CREATE TABLE patient_portal_accounts (
    id UUID NOT NULL,
    patient_id UUID,
    organization_id UUID,
    email VARCHAR(255),
    phone VARCHAR(30),
    status VARCHAR(30),
    verified_at TIMESTAMPTZ,
    last_login_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_portal_accounts PRIMARY KEY (id)
);

CREATE TABLE patient_portal_credentials (
    id UUID NOT NULL,
    portal_account_id UUID,
    password_hash VARCHAR(500),
    failed_attempts INTEGER,
    locked_until TIMESTAMPTZ,
    password_changed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_portal_credentials PRIMARY KEY (id)
);

CREATE TABLE patient_portal_sessions (
    id UUID NOT NULL,
    portal_account_id UUID,
    token_hash VARCHAR(500),
    expires_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    ip_address VARCHAR(100),
    user_agent TEXT,
    created_at TIMESTAMPTZ,
    last_used_at TIMESTAMPTZ,
    CONSTRAINT pk_patient_portal_sessions PRIMARY KEY (id)
);

CREATE TABLE document_types (
    id UUID NOT NULL,
    organization_id UUID,
    code VARCHAR(100),
    name VARCHAR(200),
    description TEXT,
    allowed_extensions JSONB,
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_document_types PRIMARY KEY (id)
);

CREATE TABLE documents (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    patient_id UUID,
    document_type_id UUID,
    entity_type VARCHAR(100),
    entity_id UUID,
    title VARCHAR(300),
    file_name VARCHAR(500),
    mime_type VARCHAR(150),
    file_size BIGINT,
    storage_provider VARCHAR(100),
    storage_key VARCHAR(1000),
    status VARCHAR(30),
    visibility VARCHAR(50),
    created_by UUID,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_documents PRIMARY KEY (id)
);

CREATE TABLE document_versions (
    id UUID NOT NULL,
    document_id UUID,
    version_number INTEGER,
    file_name VARCHAR(500),
    mime_type VARCHAR(150),
    file_size BIGINT,
    storage_key VARCHAR(1000),
    checksum VARCHAR(255),
    created_by UUID,
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_document_versions PRIMARY KEY (id),
    CONSTRAINT uq_document_versions_document_id_version_number UNIQUE (document_id, version_number)
);

CREATE TABLE audit_logs (
    id UUID NOT NULL,
    company_id UUID,
    organization_id UUID,
    branch_id UUID,
    user_id UUID,
    patient_id UUID,
    action VARCHAR(100),
    module VARCHAR(100),
    entity_type VARCHAR(100),
    entity_id UUID,
    old_values JSONB,
    new_values JSONB,
    ip_address VARCHAR(100),
    user_agent TEXT,
    request_id VARCHAR(100),
    created_at TIMESTAMPTZ,
    CONSTRAINT pk_audit_logs PRIMARY KEY (id)
);

CREATE TABLE service_masters (
    id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    department_id UUID,
    code VARCHAR(100),
    name VARCHAR(250),
    description TEXT,
    service_type VARCHAR(100),
    default_price NUMERIC(19,4),
    tax_applicable BOOLEAN,
    tax_code VARCHAR(50),
    status VARCHAR(30),
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    CONSTRAINT pk_service_masters PRIMARY KEY (id)
);

-- These explicit patient master references are added after their target tables exist.
ALTER TABLE patients
    ADD CONSTRAINT fk_patients_gender_id
        FOREIGN KEY (gender_id) REFERENCES gender_masters (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    ADD CONSTRAINT fk_patients_blood_group_id
        FOREIGN KEY (blood_group_id) REFERENCES blood_group_masters (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;

