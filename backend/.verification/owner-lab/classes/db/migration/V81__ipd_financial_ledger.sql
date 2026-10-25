CREATE TABLE ipd_financial_entries (
 id UUID PRIMARY KEY, admission_id UUID NOT NULL REFERENCES admissions(id), patient_bill_id UUID REFERENCES patient_bills(id),
 entry_type VARCHAR(30) NOT NULL CHECK(entry_type IN ('DEPOSIT','DEPOSIT_APPLIED','DEPOSIT_REFUND','CREDIT_NOTE','DEBIT_NOTE','FINANCIAL_EXCEPTION')),
 amount NUMERIC(19,4) NOT NULL CHECK(amount>=0), currency_code CHAR(3) NOT NULL,
 reason VARCHAR(500) NOT NULL, reference VARCHAR(150), idempotency_key UUID NOT NULL,
 actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(admission_id,idempotency_key)
);
CREATE TRIGGER immutable_ipd_financial_entries BEFORE UPDATE OR DELETE ON ipd_financial_entries FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE TABLE ipd_tax_versions (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), branch_id UUID REFERENCES branches(id),
 service_id UUID NOT NULL REFERENCES service_masters(id), rate NUMERIC(8,4) NOT NULL CHECK(rate>=0 AND rate<=100),
 tax_code VARCHAR(50) NOT NULL, verified_reference VARCHAR(500) NOT NULL, effective_from TIMESTAMPTZ NOT NULL,
 actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_ipd_tax_date ON ipd_tax_versions(organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),effective_from);
CREATE TRIGGER immutable_ipd_tax_versions BEFORE UPDATE OR DELETE ON ipd_tax_versions FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
ALTER TABLE patient_tax_records ADD COLUMN ipd_tax_version_id UUID REFERENCES ipd_tax_versions(id);
CREATE TABLE ipd_payer_versions (
 id UUID PRIMARY KEY, admission_id UUID NOT NULL REFERENCES admissions(id),
 payer_type VARCHAR(20) NOT NULL CHECK(payer_type IN ('SELF','INSURANCE','TPA','CASHLESS')),
 authorization_reference VARCHAR(150), approved_amount NUMERIC(19,4) NOT NULL CHECK(approved_amount>=0),
 copay NUMERIC(19,4) NOT NULL CHECK(copay>=0 AND copay<=approved_amount),
 claim_status VARCHAR(20) NOT NULL CHECK(claim_status IN ('PENDING','APPROVED','REJECTED','PAID')),
 reason VARCHAR(500) NOT NULL, actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CHECK ((claim_status IN ('APPROVED','PAID') AND authorization_reference IS NOT NULL) OR (approved_amount=0 AND copay=0))
);
CREATE TRIGGER immutable_ipd_payer_versions BEFORE UPDATE OR DELETE ON ipd_payer_versions FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();

-- Do not silently permit multiple active assignments in financial workflows.
-- If existing data violates this invariant, migration fails for explicit remediation; no records are removed.
CREATE UNIQUE INDEX uq_ipd_active_admission_assignment ON bed_assignments(admission_id) WHERE status='ACTIVE';
CREATE UNIQUE INDEX uq_ipd_active_bed_assignment ON bed_assignments(bed_id) WHERE status='ACTIVE';
CREATE FUNCTION protect_ipd_posted_charge() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF EXISTS(select 1 from ipd_charge_sources s where s.patient_charge_id=OLD.id) AND
 (TG_OP='DELETE' OR ROW(OLD.organization_id,OLD.branch_id,OLD.patient_id,OLD.service_id,OLD.admission_id,OLD.quantity,OLD.unit_price,OLD.gross_amount)
 IS DISTINCT FROM ROW(NEW.organization_id,NEW.branch_id,NEW.patient_id,NEW.service_id,NEW.admission_id,NEW.quantity,NEW.unit_price,NEW.gross_amount))
 THEN RAISE EXCEPTION 'Posted IPD financial amounts are immutable'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF; RETURN NEW;
END $$;
CREATE TRIGGER immutable_ipd_posted_charge BEFORE UPDATE OR DELETE ON patient_charges FOR EACH ROW EXECUTE FUNCTION protect_ipd_posted_charge();
