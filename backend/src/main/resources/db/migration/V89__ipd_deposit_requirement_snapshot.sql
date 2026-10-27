CREATE TABLE ipd_admission_deposit_requirements (
 admission_id UUID PRIMARY KEY REFERENCES admissions(id), price_version_id UUID NOT NULL REFERENCES service_price_versions(id),
 amount NUMERIC(19,4) NOT NULL CHECK(amount>=0), currency_code CHAR(3) NOT NULL,
 scope_branch_id UUID, locked_at TIMESTAMPTZ NOT NULL
);
CREATE TRIGGER immutable_ipd_deposit_requirement BEFORE UPDATE OR DELETE ON ipd_admission_deposit_requirements
 FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
ALTER TABLE ipd_package_consumption ADD CONSTRAINT fk_ipd_consumption_tariff FOREIGN KEY(tariff_version_id) REFERENCES service_price_versions(id);
