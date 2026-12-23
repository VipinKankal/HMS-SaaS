CREATE TABLE care_templates (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    template_name VARCHAR(120) NOT NULL,
    category VARCHAR(30) NOT NULL CHECK (
        category IN (
            'GENERAL_OPD', 'GENERAL_MEDICINE', 'CHRONIC_CARE', 'PEDIATRICS', 'ENT',
            'DERMATOLOGY', 'OPHTHALMOLOGY', 'ORTHOPEDICS', 'OBSTETRICS_GYNECOLOGY',
            'CARDIOLOGY', 'PULMONOLOGY', 'POST_OP_DISCHARGE', 'PREVENTIVE_HEALTH', 'OTHER'
        )
    ),
    custom_category_label VARCHAR(60),
    instructions TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_care_templates_custom_category CHECK (
        (category = 'OTHER' AND custom_category_label IS NOT NULL
            AND btrim(custom_category_label) <> '')
        OR (category <> 'OTHER' AND custom_category_label IS NULL)
    )
);

CREATE INDEX ix_care_templates_owner
    ON care_templates (organization_id, branch_id, owner_user_id, updated_at DESC);
