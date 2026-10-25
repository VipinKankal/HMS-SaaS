CREATE TABLE ipd_financial_review_requests (
 id UUID PRIMARY KEY, admission_id UUID NOT NULL REFERENCES admissions(id),
 review_type VARCHAR(40) NOT NULL, source_id UUID NOT NULL, reason VARCHAR(500) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), UNIQUE(admission_id,review_type,source_id)
);
-- No made-up zero tariff and no retrospective snapshot is installed for emergency care.
CREATE TRIGGER immutable_ipd_financial_review BEFORE UPDATE OR DELETE ON ipd_financial_review_requests FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE FUNCTION protect_ipd_closed_occupancy_time() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.ipd_tariff_version_id IS NOT NULL AND OLD.released_at IS NOT NULL AND OLD.released_at IS DISTINCT FROM NEW.released_at
 THEN RAISE EXCEPTION 'Closed IPD occupancy timestamp is immutable'; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_ipd_closed_occupancy_time BEFORE UPDATE ON bed_assignments FOR EACH ROW EXECUTE FUNCTION protect_ipd_closed_occupancy_time();
