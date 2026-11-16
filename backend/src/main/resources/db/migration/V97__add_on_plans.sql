CREATE TABLE add_on_plans (
    id UUID PRIMARY KEY, company_id UUID NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    name VARCHAR(100) NOT NULL, code VARCHAR(50) NOT NULL, category VARCHAR(30) NOT NULL,
    entitlement VARCHAR(255) NOT NULL, price NUMERIC(19,4) NOT NULL CHECK (price >= 0),
    billing VARCHAR(30) NOT NULL, status VARCHAR(30) NOT NULL,
    eligible_plan_codes JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL, updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_add_on_plans_company_code UNIQUE(company_id, code)
);
CREATE INDEX ix_add_on_plans_company_status ON add_on_plans(company_id, status);
