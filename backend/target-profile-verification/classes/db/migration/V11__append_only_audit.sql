-- Audit events are historical evidence, not mutable business records.
CREATE FUNCTION reject_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit records are append-only' USING ERRCODE = '55000';
END;
$$;

CREATE TRIGGER audit_logs_append_only BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION reject_audit_mutation();
CREATE TRIGGER audit_logs_no_truncate BEFORE TRUNCATE ON audit_logs
    FOR EACH STATEMENT EXECUTE FUNCTION reject_audit_mutation();
CREATE TRIGGER login_audit_logs_append_only BEFORE UPDATE OR DELETE ON login_audit_logs
    FOR EACH ROW EXECUTE FUNCTION reject_audit_mutation();
CREATE TRIGGER login_audit_logs_no_truncate BEFORE TRUNCATE ON login_audit_logs
    FOR EACH STATEMENT EXECUTE FUNCTION reject_audit_mutation();

CREATE INDEX ix_audit_logs_tenant_time ON audit_logs(organization_id, branch_id, created_at DESC);
