CREATE TABLE laboratory_package_price_operations (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 actor_id UUID NOT NULL REFERENCES users(id), package_id UUID NOT NULL REFERENCES lab_packages(id),
 composition_version_id UUID NOT NULL REFERENCES lab_package_composition_versions(id),
 branch_id UUID REFERENCES branches(id), package_price NUMERIC(19,4) NOT NULL CHECK(package_price>=0),
 mrp NUMERIC(19,4) CHECK(mrp>=0), selling_price NUMERIC(19,4) CHECK(selling_price>=0),
 effective_from TIMESTAMPTZ NOT NULL, reason VARCHAR(500) NOT NULL,
 base_version_id UUID REFERENCES lab_package_prices(id),
 effective_base_version_id UUID REFERENCES lab_package_prices(id),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), published_version_id UUID REFERENCES lab_package_prices(id)
);
CREATE FUNCTION protect_laboratory_package_price() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 RAISE EXCEPTION 'Published laboratory package pricing is immutable';
END $$;
CREATE TRIGGER immutable_laboratory_package_price BEFORE UPDATE OR DELETE ON lab_package_prices
 FOR EACH ROW EXECUTE FUNCTION protect_laboratory_package_price();
