ALTER TABLE branch_onboarding
    ADD COLUMN monthly_visits_estimate INTEGER,
    ADD COLUMN system_users_estimate INTEGER;

ALTER TABLE branch_onboarding
    ADD CONSTRAINT ck_branch_onboarding_monthly_visits_estimate
        CHECK (monthly_visits_estimate IS NULL OR monthly_visits_estimate >= 0),
    ADD CONSTRAINT ck_branch_onboarding_system_users_estimate
        CHECK (system_users_estimate IS NULL OR system_users_estimate >= 0);
