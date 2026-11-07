ALTER TABLE plans
    ADD COLUMN branch_id UUID;

ALTER TABLE plans
    ADD CONSTRAINT fk_plans_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id);

CREATE INDEX ix_plans_branch_scope
    ON plans (company_id, branch_id, status);
