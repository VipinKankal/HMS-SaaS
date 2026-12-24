ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS session_id UUID;

CREATE UNIQUE INDEX IF NOT EXISTS uq_audit_logs_cross_doctor_report_session
    ON audit_logs (user_id, session_id, entity_type, entity_id)
    WHERE module = 'DOCTOR'
      AND action = 'CROSS_DOCTOR_REPORT_VIEWED'
      AND session_id IS NOT NULL
      AND entity_id IS NOT NULL;
