ALTER TABLE branch_onboarding
    ADD COLUMN scheduled_visit_time TIME,
    ADD COLUMN visit_report_submitted_at TIMESTAMPTZ,
    ADD COLUMN visit_report_submitted_by UUID,
    ADD COLUMN site_visit_custom_plan JSONB,
    ADD COLUMN recommended_plan_snapshot JSONB;
