-- Free text is preserved; no old package is silently made financially eligible.
INSERT INTO permissions(id,code,name,module,action,status,created_at)
 SELECT gen_random_uuid(),'IPD_PACKAGE_ACTIVATE','Activate clinically eligible IPD package','IPD','ACTIVATE','ACTIVE',now()
 WHERE NOT EXISTS(select 1 from permissions where code='IPD_PACKAGE_ACTIVATE');
-- No default role grants: package activation is a separately assigned privileged duty.
CREATE TABLE ipd_package_coverage_versions (
 id UUID PRIMARY KEY, package_id UUID NOT NULL REFERENCES ipd_packages(id), definition_version_id UUID NOT NULL REFERENCES ipd_package_versions(id),
 start_policy VARCHAR(40) NOT NULL CHECK(start_policy='AUTHORIZED_ACTIVATION'), includes_admission_fee BOOLEAN NOT NULL,
 includes_accommodation BOOLEAN NOT NULL, accommodation_kind VARCHAR(30), accommodation_service_id UUID,
 included_days INTEGER NOT NULL CHECK(included_days>0), upgrades_allowed BOOLEAN NOT NULL,
 approval_reference VARCHAR(500) NOT NULL, actor_id UUID NOT NULL REFERENCES users(id),
 effective_from TIMESTAMPTZ NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CHECK(NOT includes_accommodation OR (accommodation_kind IN ('IPD_WARD','IPD_ROOM') AND accommodation_service_id IS NOT NULL))
);
CREATE TRIGGER immutable_ipd_package_coverage BEFORE UPDATE OR DELETE ON ipd_package_coverage_versions FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE TABLE ipd_package_clinical_confirmations (
 id UUID PRIMARY KEY, admission_id UUID NOT NULL REFERENCES admissions(id), package_id UUID NOT NULL REFERENCES ipd_packages(id),
 definition_version_id UUID NOT NULL REFERENCES ipd_package_versions(id), reason VARCHAR(500) NOT NULL,
 actor_id UUID NOT NULL REFERENCES users(id), confirmed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER immutable_ipd_package_clinical BEFORE UPDATE OR DELETE ON ipd_package_clinical_confirmations FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE TABLE ipd_package_activations (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), branch_id UUID NOT NULL REFERENCES branches(id),
 admission_id UUID NOT NULL REFERENCES admissions(id), package_id UUID NOT NULL REFERENCES ipd_packages(id),
 definition_version_id UUID NOT NULL REFERENCES ipd_package_versions(id), coverage_version_id UUID NOT NULL REFERENCES ipd_package_coverage_versions(id),
 price_version_id UUID NOT NULL REFERENCES service_price_versions(id), amount NUMERIC(19,4) NOT NULL CHECK(amount>=0), currency_code CHAR(3) NOT NULL,
 activated_at TIMESTAMPTZ NOT NULL, coverage_end TIMESTAMPTZ NOT NULL, includes_admission_fee BOOLEAN NOT NULL,
 includes_accommodation BOOLEAN NOT NULL, accommodation_category VARCHAR(100), accommodation_tariff_version_id UUID REFERENCES service_price_versions(id),
 accommodation_daily_tariff NUMERIC(19,4), upgrades_allowed BOOLEAN NOT NULL, included_services JSONB NOT NULL,
 clinical_confirmation_id UUID NOT NULL REFERENCES ipd_package_clinical_confirmations(id), actor_id UUID NOT NULL REFERENCES users(id),
 authorization_reference VARCHAR(500) NOT NULL, idempotency_key UUID NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(admission_id,idempotency_key), CHECK(coverage_end>activated_at)
);
CREATE TRIGGER immutable_ipd_package_activation BEFORE UPDATE OR DELETE ON ipd_package_activations FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE TABLE ipd_package_adjustment_requests (
 id UUID PRIMARY KEY, activation_id UUID NOT NULL REFERENCES ipd_package_activations(id), request_type VARCHAR(20) NOT NULL CHECK(request_type IN ('CANCELLATION','CONVERSION')),
 replacement_package_id UUID REFERENCES ipd_packages(id), clinical_confirmation_id UUID REFERENCES ipd_package_clinical_confirmations(id),
 reason VARCHAR(500) NOT NULL, actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE ipd_package_adjustment_decisions (
 id UUID PRIMARY KEY, request_id UUID NOT NULL UNIQUE REFERENCES ipd_package_adjustment_requests(id),
 decision VARCHAR(20) NOT NULL CHECK(decision IN ('APPROVED','REJECTED')), reason VARCHAR(500) NOT NULL,
 actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER immutable_ipd_package_adjustment_request BEFORE UPDATE OR DELETE ON ipd_package_adjustment_requests FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE TRIGGER immutable_ipd_package_adjustment_decision BEFORE UPDATE OR DELETE ON ipd_package_adjustment_decisions FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE TABLE ipd_package_consumption (
 id UUID PRIMARY KEY, activation_id UUID NOT NULL REFERENCES ipd_package_activations(id), source_key VARCHAR(150) NOT NULL UNIQUE,
 service_type VARCHAR(40) NOT NULL, service_id UUID NOT NULL, performed_at TIMESTAMPTZ NOT NULL,
 quantity INTEGER NOT NULL CHECK(quantity>0), locked_unit_tariff NUMERIC(19,4) NOT NULL CHECK(locked_unit_tariff>=0),
 tariff_version_id UUID NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER immutable_ipd_package_consumption BEFORE UPDATE OR DELETE ON ipd_package_consumption FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
