-- Batch 2 only: Tables 04-06 from the canonical database specification.
-- IDs and audit timestamps are application-assigned; therefore no column defaults are defined.

CREATE TABLE plans (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) NOT NULL,
    description TEXT,
    billing_cycle VARCHAR(30) NOT NULL,
    price NUMERIC(19,4) NOT NULL,
    currency_code CHAR(3) NOT NULL,
    trial_days INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_plans_company_code UNIQUE (company_id, code),
    CONSTRAINT fk_plans_company
        FOREIGN KEY (company_id) REFERENCES companies (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE
);

CREATE TABLE features (
    id UUID PRIMARY KEY,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(100),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_features_code UNIQUE (code)
);

CREATE TABLE plan_features (
    id UUID PRIMARY KEY,
    plan_id UUID NOT NULL,
    feature_id UUID NOT NULL,
    enabled BOOLEAN NOT NULL,
    limits_json JSONB,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_plan_features_plan_feature UNIQUE (plan_id, feature_id),
    CONSTRAINT fk_plan_features_plan
        FOREIGN KEY (plan_id) REFERENCES plans (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_plan_features_feature
        FOREIGN KEY (feature_id) REFERENCES features (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE
);
