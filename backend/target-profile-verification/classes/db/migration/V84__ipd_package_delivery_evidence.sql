CREATE TABLE ipd_package_service_deliveries (
 source_key VARCHAR(150) PRIMARY KEY, admission_id UUID NOT NULL REFERENCES admissions(id),
 service_type VARCHAR(40) NOT NULL CHECK(service_type IN ('LAB','RADIOLOGY')), service_id UUID NOT NULL,
 performed_at TIMESTAMPTZ NOT NULL, confirmation_reference VARCHAR(500) NOT NULL,
 actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER immutable_ipd_package_service_delivery BEFORE UPDATE OR DELETE ON ipd_package_service_deliveries FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
