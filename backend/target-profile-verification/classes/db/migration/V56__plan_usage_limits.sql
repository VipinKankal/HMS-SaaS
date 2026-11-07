ALTER TABLE plans
    ADD COLUMN monthly_visit_limit INTEGER,
    ADD COLUMN user_limit INTEGER;

ALTER TABLE plans
    ADD CONSTRAINT ck_plans_monthly_visit_limit
        CHECK (monthly_visit_limit IS NULL OR monthly_visit_limit >= 0),
    ADD CONSTRAINT ck_plans_user_limit
        CHECK (user_limit IS NULL OR user_limit >= 0);
